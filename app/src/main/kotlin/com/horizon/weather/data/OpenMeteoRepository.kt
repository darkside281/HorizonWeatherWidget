package com.horizon.weather.data

import com.horizon.weather.model.AlertSeverity
import com.horizon.weather.model.DailyPoint
import com.horizon.weather.model.HourlyPoint
import com.horizon.weather.model.HourlyPollenPoint
import com.horizon.weather.model.MinutelyRainPoint
import com.horizon.weather.model.PollenBreakdown
import com.horizon.weather.model.SavedLocation
import com.horizon.weather.model.WeatherAlert
import com.horizon.weather.model.WeatherCondition
import com.horizon.weather.model.WeatherSnapshot
import com.horizon.weather.model.degreesToCompass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.PI
import kotlin.math.roundToInt

class OpenMeteoRepository {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun searchCities(query: String): List<SavedLocation> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=6&language=en&format=json"
        val body = httpGet(url)
        val response = json.decodeFromString<GeocodingResponse>(body)
        response.results.orEmpty().map { item ->
            val regionParts = listOfNotNull(item.admin1, item.country).filter { it.isNotBlank() }
            SavedLocation(
                name = item.name,
                region = regionParts.joinToString(", "),
                latitude = item.latitude,
                longitude = item.longitude,
            )
        }
    }

    suspend fun fetchForecast(location: SavedLocation): WeatherSnapshot = withContext(Dispatchers.IO) {
        val forecastUrl = buildString {
            append("https://api.open-meteo.com/v1/forecast")
            append("?latitude=${location.latitude}&longitude=${location.longitude}")
            append("&current=temperature_2m,relative_humidity_2m,apparent_temperature,dew_point_2m,cloud_cover,is_day,weather_code,wind_speed_10m,wind_direction_10m,wind_gusts_10m,surface_pressure")
            append("&minutely_15=precipitation&forecast_minutely_15=8")
            append("&hourly=temperature_2m,apparent_temperature,relative_humidity_2m,dew_point_2m,cloud_cover,precipitation_probability,precipitation,weather_code,is_day,visibility,uv_index,surface_pressure,wind_speed_10m,wind_gusts_10m,wind_direction_10m")
            append("&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max,precipitation_sum,uv_index_max,wind_speed_10m_max,wind_gusts_10m_max,wind_direction_10m_dominant")
            append("&timezone=auto&past_days=1&forecast_days=10")
        }
        val body = httpGet(forecastUrl)
        val dto = json.decodeFromString<ForecastResponse>(body)

        // Fetch Air Quality (PM2.5, PM10, NO2) & 3-day Hourly Pollen (Tree, Grass, Weed) in best-effort mode
        val aqDto = runCatching {
            val aqUrl = "https://air-quality-api.open-meteo.com/v1/air-quality" +
                "?latitude=${location.latitude}&longitude=${location.longitude}" +
                "&current=european_aqi,pm2_5,pm10,nitrogen_dioxide,alder_pollen,birch_pollen,olive_pollen,grass_pollen,mugwort_pollen,ragweed_pollen" +
                "&hourly=alder_pollen,birch_pollen,grass_pollen,mugwort_pollen&timezone=auto&forecast_days=3"
            json.decodeFromString<AirQualityResponse>(httpGet(aqUrl))
        }.getOrNull()

        val currentTime = runCatching { LocalDateTime.parse(dto.current.time) }.getOrNull()
        val currentLocalDate = currentTime?.toLocalDate() ?: LocalDate.now()
        val lastYearDate = currentLocalDate.minusYears(1)
        val histDto = runCatching {
            val histUrl = "https://archive-api.open-meteo.com/v1/archive" +
                "?latitude=${location.latitude}&longitude=${location.longitude}" +
                "&start_date=$lastYearDate&end_date=$lastYearDate" +
                "&daily=temperature_2m_max,temperature_2m_min&timezone=auto"
            json.decodeFromString<HistoricalArchiveResponse>(httpGet(histUrl))
        }.getOrNull()
        val currentDateStr = currentLocalDate.toString()
        val todayDailyIdx = dto.daily.time.indexOfFirst { it == currentDateStr }.coerceAtLeast(0)
        val sunriseTime = dto.daily.sunrise.getOrNull(todayDailyIdx)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        val sunsetTime = dto.daily.sunset.getOrNull(todayDailyIdx)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        val isGoldenHour = currentTime != null && sunsetTime != null &&
            abs(Duration.between(currentTime, sunsetTime).toMinutes()) <= 50

        val currentCondition = mapWmoCode(
            code = dto.current.weatherCode,
            isDay = dto.current.isDay == 1,
            isGoldenHour = isGoldenHour,
        )

        val highC = dto.daily.tempMax.getOrNull(todayDailyIdx)?.roundToInt() ?: dto.current.temp.roundToInt()
        val lowC = dto.daily.tempMin.getOrNull(todayDailyIdx)?.roundToInt() ?: dto.current.temp.roundToInt()

        val startIndex = dto.hourly.time.indexOfFirst { it >= dto.current.time }.coerceAtLeast(0)
        val rawHours = (startIndex until (startIndex + 168).coerceAtMost(dto.hourly.time.size)).map { i ->
            val dt = runCatching { LocalDateTime.parse(dto.hourly.time[i]) }.getOrNull()
            val label = dt?.format(DateTimeFormatter.ofPattern("h a", Locale.US))?.lowercase() ?: dto.hourly.time[i]
            val cond = mapWmoCode(
                code = dto.hourly.weatherCode.getOrElse(i) { 0 },
                isDay = dto.hourly.isDay.getOrElse(i) { 1 } == 1,
                isGoldenHour = false,
            )
            val hWindDir = dto.hourly.windDirection.getOrElse(i) { dto.current.windDirection }.roundToInt()
            val hDayOffset = if (dt != null) {
                ChronoUnit.DAYS.between(currentLocalDate, dt.toLocalDate()).toInt().coerceAtLeast(0)
            } else {
                0
            }
            val point = HourlyPoint(
                timeLabel = if (i == startIndex) "Now" else label,
                tempC = dto.hourly.temp.getOrElse(i) { dto.current.temp }.roundToInt(),
                condition = cond,
                precipChance = dto.hourly.precipProb.getOrElse(i) { 0 },
                precipMm = dto.hourly.precipitation.getOrElse(i) { 0.0 }.toFloat(),
                dayOffset = hDayOffset,
                feelsLikeC = dto.hourly.apparentTemp.getOrElse(i) { dto.hourly.temp.getOrElse(i) { dto.current.temp } }.roundToInt(),
                humidity = dto.hourly.humidity.getOrElse(i) { dto.current.humidity },
                windKmh = dto.hourly.windSpeed.getOrElse(i) { dto.current.windSpeed }.roundToInt(),
                windGustsKmh = dto.hourly.windGusts.getOrElse(i) { dto.current.windGusts }.roundToInt(),
                windCompass = degreesToCompass(hWindDir),
                windDirectionDeg = hWindDir,
                uvIndex = dto.hourly.uvIndex.getOrElse(i) { 0.0 }.toFloat(),
                dewPointC = dto.hourly.dewPoint.getOrElse(i) { dto.current.dewPoint }.roundToInt(),
                cloudCoverPct = dto.hourly.cloudCover.getOrElse(i) { dto.current.cloudCover }.coerceIn(0, 100),
                visibilityKm = ((dto.hourly.visibility.getOrElse(i) { 16000.0 }) / 1000.0).roundToInt().coerceAtLeast(1),
                pressureHpa = dto.hourly.surfacePressure.getOrElse(i) { dto.current.surfacePressure }.roundToInt(),
            )
            dt to point
        }

        val mergedHours = mutableListOf<HourlyPoint>()
        var sunsetInserted = false
        for (idx in rawHours.indices) {
            val (dt, point) = rawHours[idx]
            mergedHours.add(point)
            if (!sunsetInserted && sunsetTime != null && dt != null) {
                val nextDt = rawHours.getOrNull(idx + 1)?.first
                if (nextDt != null && !sunsetTime.isBefore(dt) && sunsetTime.isBefore(nextDt)) {
                    mergedHours.add(
                        HourlyPoint(
                            timeLabel = sunsetTime.format(DateTimeFormatter.ofPattern("h:mm a", Locale.US)).lowercase(),
                            tempC = point.tempC,
                            condition = WeatherCondition.GOLDEN_HOUR,
                            precipChance = point.precipChance,
                            precipMm = 0f,
                            isSunset = true,
                        )
                    )
                    sunsetInserted = true
                }
            }
        }

        val dailyTimeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
        val rainyConditions = setOf(
            WeatherCondition.DRIZZLE,
            WeatherCondition.LIGHT_RAIN,
            WeatherCondition.RAINY,
            WeatherCondition.SLEET,
            WeatherCondition.THUNDERSTORM,
            WeatherCondition.HAIL,
        )
        val remainingTodayHours = mergedHours.filter { it.dayOffset == 0 && !it.isSunrise && !it.isSunset }
        val dailyList = (todayDailyIdx until dto.daily.time.size).mapIndexed { offset, i ->
            val date = runCatching { LocalDate.parse(dto.daily.time[i]) }.getOrNull()
            val dayName = when (offset) {
                0 -> "Today"
                else -> date?.dayOfWeek?.getDisplayName(TextStyle.SHORT, Locale.US) ?: "Day ${offset + 1}"
            }
            val windDir = dto.daily.windDirectionDominant.getOrElse(i) { 225.0 }.roundToInt()
            val daySunrise = dto.daily.sunrise.getOrNull(i)?.let {
                runCatching { LocalDateTime.parse(it).format(dailyTimeFmt).lowercase() }.getOrNull()
            }.orEmpty()
            val daySunset = dto.daily.sunset.getOrNull(i)?.let {
                runCatching { LocalDateTime.parse(it).format(dailyTimeFmt).lowercase() }.getOrNull()
            }.orEmpty()
            val apiCondition = mapWmoCode(dto.daily.weatherCode.getOrElse(i) { 0 }, isDay = true, isGoldenHour = false)
            val apiPrecipChance = dto.daily.precipProbMax.getOrElse(i) { 0 }
            val effectivePrecipChance = if (offset == 0 && remainingTodayHours.isNotEmpty()) {
                remainingTodayHours.maxOf { it.precipChance }
            } else {
                apiPrecipChance
            }
            val effectiveCondition = if (
                offset == 0 &&
                apiCondition in rainyConditions &&
                effectivePrecipChance < 25 &&
                remainingTodayHours.isNotEmpty() &&
                remainingTodayHours.none { it.condition in rainyConditions }
            ) {
                remainingTodayHours.first().condition
            } else {
                apiCondition
            }
            DailyPoint(
                dayLabel = dayName,
                condition = effectiveCondition,
                lowC = dto.daily.tempMin.getOrElse(i) { 0.0 }.roundToInt(),
                highC = dto.daily.tempMax.getOrElse(i) { 0.0 }.roundToInt(),
                precipChance = effectivePrecipChance,
                windKmh = dto.daily.windSpeedMax.getOrElse(i) { 12.0 }.roundToInt(),
                windCompass = degreesToCompass(windDir),
                precipMm = dto.daily.precipSum.getOrElse(i) { 0.0 }.toFloat(),
                uvMax = dto.daily.uvIndexMax.getOrElse(i) { 2.0 }.toFloat(),
                windGustsKmh = dto.daily.windGustsMax.getOrElse(i) { 18.0 }.roundToInt(),
                sunriseLabel = daySunrise,
                sunsetLabel = daySunset,
            )
        }

        val visibilityKm = ((dto.hourly.visibility.getOrElse(startIndex) { 16000.0 }) / 1000.0).roundToInt().coerceAtLeast(1)
        val uvIndex = dto.hourly.uvIndex.getOrElse(startIndex) { 2.0 }.toFloat()
        val windDir = dto.current.windDirection.roundToInt()
        val gustsKmh = dto.current.windGusts.roundToInt()
        val pressureHpa = dto.current.surfacePressure.roundToInt()
        val dewPointC = dto.current.dewPoint.roundToInt()
        val cloudCoverPct = dto.current.cloudCover.coerceIn(0, 100)

        // 1. Yesterday vs. Today comparison at the exact same clock hour (-24h)
        val yesterdayTempDiffC = if (startIndex >= 24 && startIndex - 24 < dto.hourly.temp.size) {
            dto.current.temp.roundToInt() - dto.hourly.temp[startIndex - 24].roundToInt()
        } else {
            null
        }

        // 2. Barometric pressure trend (comparing now vs 3 hours ago)
        val pressure3hAgo = if (startIndex >= 3) dto.hourly.surfacePressure.getOrNull(startIndex - 3) else null
        val pressureTrend = if (pressure3hAgo != null) {
            val delta = dto.current.surfacePressure - pressure3hAgo
            when {
                delta >= 1.2 -> "Rising"
                delta <= -1.2 -> "Falling"
                else -> "Steady"
            }
        } else {
            "Steady"
        }

        // 3. Today's UV Peak & SPF safety window
        val todayHourIndices = dto.hourly.time.indices.filter { dto.hourly.time[it].startsWith(currentDateStr) }
        val hourFmt = DateTimeFormatter.ofPattern("ha", Locale.US)
        var peakUvVal = 0.0
        var peakUvIdx = -1
        val spfHourIndices = mutableListOf<Int>()
        for (idx in todayHourIndices) {
            val u = dto.hourly.uvIndex.getOrElse(idx) { 0.0 }
            if (u > peakUvVal) {
                peakUvVal = u
                peakUvIdx = idx
            }
            if (u >= 3.0) spfHourIndices.add(idx)
        }
        val uvPeakLabel = if (peakUvIdx >= 0 && peakUvVal >= 0.5) {
            val peakTimeStr = runCatching {
                LocalDateTime.parse(dto.hourly.time[peakUvIdx]).format(hourFmt).lowercase()
            }.getOrDefault("")
            "Peak ${String.format(Locale.US, "%.0f", peakUvVal)} at $peakTimeStr"
        } else {
            ""
        }
        val uvSafetyAdvice = if (spfHourIndices.isNotEmpty()) {
            val firstStr = runCatching {
                LocalDateTime.parse(dto.hourly.time[spfHourIndices.first()]).format(hourFmt).lowercase()
            }.getOrDefault("")
            val lastStr = runCatching {
                LocalDateTime.parse(dto.hourly.time[spfHourIndices.last()]).format(hourFmt).lowercase()
            }.getOrDefault("")
            val spfLevel = if (peakUvVal >= 6.0) "SPF 50+" else "SPF 30+"
            if (firstStr.isNotEmpty() && lastStr.isNotEmpty() && firstStr != lastStr) {
                "$spfLevel • $firstStr–$lastStr"
            } else {
                "$spfLevel recommended"
            }
        } else {
            "No SPF needed today"
        }

        val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
        val sunriseLabel = sunriseTime?.format(timeFmt)?.lowercase() ?: "6:30 am"
        val sunsetLabel = sunsetTime?.format(timeFmt)?.lowercase() ?: "6:30 pm"
        val daylightProgress = if (currentTime != null && sunriseTime != null && sunsetTime != null) {
            val total = Duration.between(sunriseTime, sunsetTime).toMinutes().coerceAtLeast(1)
            val elapsed = Duration.between(sunriseTime, currentTime).toMinutes()
            (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        } else {
            0.5f
        }

        val (moonName, moonIllum) = computeMoonPhase(currentTime?.toLocalDate() ?: LocalDate.now())

        val aqi = aqDto?.current?.europeanAqi ?: 22
        val aqiLabel = when {
            aqi <= 20 -> "Good"
            aqi <= 40 -> "Fair"
            aqi <= 60 -> "Moderate"
            aqi <= 80 -> "Poor"
            else -> "Very Poor"
        }
        val pm25 = aqDto?.current?.pm25?.toFloat() ?: 5.0f
        val pm10 = aqDto?.current?.pm10?.toFloat() ?: 11.0f
        val no2 = aqDto?.current?.no2?.toFloat() ?: 14.0f
        val treeGrains = listOfNotNull(
            aqDto?.current?.alderPollen,
            aqDto?.current?.birchPollen,
            aqDto?.current?.olivePollen,
        ).maxOrNull()?.roundToInt() ?: 0
        val grassGrains = aqDto?.current?.grassPollen?.roundToInt() ?: 0
        val weedGrains = listOfNotNull(
            aqDto?.current?.mugwortPollen,
            aqDto?.current?.ragweedPollen,
        ).maxOrNull()?.roundToInt() ?: 0

        val pollen = PollenBreakdown(
            treeLevel = grainsToPollenLevel(treeGrains),
            treeGrains = treeGrains,
            grassLevel = grainsToPollenLevel(grassGrains),
            grassGrains = grassGrains,
            weedLevel = grainsToPollenLevel(weedGrains),
            weedGrains = weedGrains,
        )
        val pollenLevel = grainsToPollenLevel(maxOf(treeGrains, grassGrains, weedGrains))

        val aqHourly = aqDto?.hourly
        val hourlyPollen = if (aqHourly != null && aqHourly.time.isNotEmpty()) {
            val pFmt = DateTimeFormatter.ofPattern("h a", Locale.US)
            aqHourly.time.indices.mapNotNull { idx ->
                val dt = runCatching { LocalDateTime.parse(aqHourly.time[idx]) }.getOrNull() ?: return@mapNotNull null
                val dayOff = ChronoUnit.DAYS.between(currentLocalDate, dt.toLocalDate()).toInt()
                if (dayOff !in 0..2) return@mapNotNull null
                val tG = maxOf(
                    aqHourly.alderPollen.getOrNull(idx)?.roundToInt() ?: 0,
                    aqHourly.birchPollen.getOrNull(idx)?.roundToInt() ?: 0,
                )
                val gG = aqHourly.grassPollen.getOrNull(idx)?.roundToInt() ?: 0
                val wG = aqHourly.mugwortPollen.getOrNull(idx)?.roundToInt() ?: 0
                HourlyPollenPoint(
                    timeLabel = dt.format(pFmt).lowercase(),
                    dayOffset = dayOff,
                    treeGrains = tG,
                    grassGrains = gG,
                    weedGrains = wG,
                )
            }
        } else {
            emptyList()
        }

        val lastYearLowC = histDto?.daily?.tempMin?.firstOrNull()?.roundToInt()
        val lastYearHighC = histDto?.daily?.tempMax?.firstOrNull()?.roundToInt()
        val lastYearYear = if (lastYearLowC != null && lastYearHighC != null) lastYearDate.year else null

        val alert = deriveWeatherAlert(
            condition = currentCondition,
            wmoCode = dto.current.weatherCode,
            gustsKmh = gustsKmh,
            tempC = dto.current.temp.roundToInt(),
            humidity = dto.current.humidity,
            maxHourlyMm = mergedHours.take(6).maxOfOrNull { it.precipMm } ?: 0f,
        )

        val minutelyDto = dto.minutely15
        val minutelyRain = if (minutelyDto != null && minutelyDto.time.isNotEmpty()) {
            val mStart = minutelyDto.time.indexOfFirst { it >= dto.current.time }.coerceAtLeast(0)
            val labels = listOf("Now", "+15m", "+30m", "+45m", "+60m", "+75m")
            labels.indices.mapNotNull { offset ->
                val idx = mStart + offset
                if (idx >= minutelyDto.time.size) return@mapNotNull null
                MinutelyRainPoint(
                    label = labels[offset],
                    precipMm = minutelyDto.precipitation.getOrElse(idx) { 0.0 }.toFloat().coerceAtLeast(0f),
                )
            }
        } else {
            emptyList()
        }

        WeatherSnapshot(
            locationName = location.name,
            region = location.region,
            latitude = location.latitude,
            longitude = location.longitude,
            tempC = dto.current.temp.roundToInt(),
            feelsLikeC = dto.current.apparentTemp.roundToInt(),
            highC = highC,
            lowC = lowC,
            condition = currentCondition,
            isDay = dto.current.isDay == 1,
            headline = "${currentCondition.label}. High ${highC}°C, low ${lowC}°C.",
            humidity = dto.current.humidity,
            windKmh = dto.current.windSpeed.roundToInt(),
            windGustsKmh = gustsKmh,
            windDirectionDeg = windDir,
            windCompass = degreesToCompass(windDir),
            pressureHpa = pressureHpa,
            pressureTrend = pressureTrend,
            dewPointC = dewPointC,
            cloudCoverPct = cloudCoverPct,
            yesterdayTempDiffC = yesterdayTempDiffC,
            uvIndex = uvIndex,
            uvPeakLabel = uvPeakLabel,
            uvSafetyAdvice = uvSafetyAdvice,
            visibilityKm = visibilityKm,
            sunriseLabel = sunriseLabel,
            sunsetLabel = sunsetLabel,
            daylightProgress = daylightProgress,
            moonPhaseName = moonName,
            moonIllumination = moonIllum,
            aqiEuropean = aqi,
            aqiLabel = aqiLabel,
            pm25 = pm25,
            pm10 = pm10,
            no2 = no2,
            pollenLevel = pollenLevel,
            pollen = pollen,
            hourlyPollen = hourlyPollen,
            lastYearYear = lastYearYear,
            lastYearLowC = lastYearLowC,
            lastYearHighC = lastYearHighC,
            alert = alert,
            minutelyRain = minutelyRain,
            hourly = mergedHours.take(168),
            daily = dailyList,
            isDemo = false,
            updatedLabel = "Live • Open-Meteo",
        )
    }

    private fun grainsToPollenLevel(grains: Int): String = when {
        grains <= 0 -> "None"
        grains <= 15 -> "Low"
        grains <= 50 -> "Moderate"
        grains <= 120 -> "High"
        else -> "Very High"
    }

    private fun deriveWeatherAlert(
        condition: WeatherCondition,
        wmoCode: Int,
        gustsKmh: Int,
        tempC: Int,
        humidity: Int,
        maxHourlyMm: Float,
    ): WeatherAlert? = when {
        condition == WeatherCondition.THUNDERSTORM -> WeatherAlert(
            severity = AlertSeverity.AMBER,
            title = "Amber Thunderstorm Warning",
            description = "Active thunderstorms with gusts up to $gustsKmh km/h and heavy downpours expected.",
            validUntil = "Next 6 hours",
        )
        condition == WeatherCondition.HAIL -> WeatherAlert(
            severity = AlertSeverity.AMBER,
            title = "Amber Hailstorm Warning",
            description = "Sharp hail showers and gusty winds passing through — take shelter outdoors.",
            validUntil = "Next 6 hours",
        )
        condition == WeatherCondition.SLEET -> WeatherAlert(
            severity = AlertSeverity.AMBER,
            title = "Amber Ice & Sleet Warning",
            description = "Sleet and freezing rain ($tempC°C) can make roads and pavements very slippery.",
            validUntil = "Next 6 hours",
        )
        condition == WeatherCondition.HEAVY_SNOW -> WeatherAlert(
            severity = AlertSeverity.AMBER,
            title = "Amber Heavy Snow Warning",
            description = "Heavy blowing snow ($tempC°C) may cause deep drifts and travel disruption.",
            validUntil = "Today",
        )
        gustsKmh >= 55 -> WeatherAlert(
            severity = AlertSeverity.AMBER,
            title = "Amber High Wind Warning",
            description = "Strong wind gusts reaching $gustsKmh km/h may cause travel disruption.",
            validUntil = "Today",
        )
        maxHourlyMm >= 3.0f -> WeatherAlert(
            severity = AlertSeverity.YELLOW,
            title = "Yellow Heavy Rain Warning",
            description = "Rainfall rates near ${String.format(Locale.US, "%.1f", maxHourlyMm)} mm/hr could cause surface water.",
            validUntil = "Next 6 hours",
        )
        wmoCode == 48 -> WeatherAlert(
            severity = AlertSeverity.YELLOW,
            title = "Yellow Freezing Fog & Frost",
            description = "Freezing fog ($tempC°C) may leave frost and icy patches on roads and trees.",
            validUntil = "Morning",
        )
        condition == WeatherCondition.SNOWY && tempC <= 0 -> WeatherAlert(
            severity = AlertSeverity.YELLOW,
            title = "Yellow Snow & Ice Advisory",
            description = "Freezing conditions ($tempC°C) with snow flurries may create slippery surfaces.",
            validUntil = "Overnight",
        )
        tempC <= 0 || (tempC <= 1 && (humidity >= 80 || maxHourlyMm >= 0.2f)) -> WeatherAlert(
            severity = AlertSeverity.YELLOW,
            title = "Yellow Frost & Ice Watch",
            description = "Near-freezing air ($tempC°C) — watch for frost and icy patches on paths and roads.",
            validUntil = "Until it warms up",
        )
        else -> null
    }

    private fun computeMoonPhase(date: LocalDate): Pair<String, Int> {
        // Known New Moon reference: 2024-01-11
        val synodicMonth = 29.53058867
        val daysSince = ChronoUnit.DAYS.between(LocalDate.of(2024, 1, 11), date).toDouble()
        val age = ((daysSince % synodicMonth) + synodicMonth) % synodicMonth
        val fraction = age / synodicMonth
        val illumination = ((1.0 - cos(fraction * 2.0 * PI)) / 2.0 * 100.0).roundToInt().coerceIn(0, 100)
        val name = when {
            age < 1.85 -> "New Moon"
            age < 5.54 -> "Waxing Crescent"
            age < 9.23 -> "First Quarter"
            age < 12.92 -> "Waxing Gibbous"
            age < 16.61 -> "Full Moon"
            age < 20.30 -> "Waning Gibbous"
            age < 23.99 -> "Last Quarter"
            age < 27.68 -> "Waning Crescent"
            else -> "New Moon"
        }
        return name to illumination
    }

    private fun mapWmoCode(code: Int, isDay: Boolean, isGoldenHour: Boolean): WeatherCondition = when (code) {
        0 -> when {
            isGoldenHour -> WeatherCondition.GOLDEN_HOUR
            isDay -> WeatherCondition.SUNNY
            else -> WeatherCondition.CLEAR_NIGHT
        }
        1 -> if (isGoldenHour) WeatherCondition.GOLDEN_HOUR else WeatherCondition.PARTLY_CLOUDY
        2 -> WeatherCondition.MOSTLY_CLOUDY
        3 -> WeatherCondition.OVERCAST
        45, 48 -> WeatherCondition.FOGGY
        51, 53, 55 -> WeatherCondition.DRIZZLE
        56, 57, 66, 67 -> WeatherCondition.SLEET
        61, 80 -> WeatherCondition.LIGHT_RAIN
        63, 65, 81, 82 -> WeatherCondition.RAINY
        71, 73, 77, 85 -> WeatherCondition.SNOWY
        75, 86 -> WeatherCondition.HEAVY_SNOW
        95 -> WeatherCondition.THUNDERSTORM
        96, 99 -> WeatherCondition.HAIL
        else -> WeatherCondition.MOSTLY_CLOUDY
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "HorizonWeather/1.0")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("HTTP $code: $text")
            text
        } finally {
            conn.disconnect()
        }
    }
}

@Serializable
private data class GeocodingResponse(
    val results: List<GeocodingResult>? = null,
)

@Serializable
private data class GeocodingResult(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String? = null,
    val admin1: String? = null,
)

@Serializable
private data class ForecastResponse(
    val current: CurrentDto,
    @SerialName("minutely_15") val minutely15: Minutely15Dto? = null,
    val hourly: HourlyDto,
    val daily: DailyDto,
)

@Serializable
private data class Minutely15Dto(
    val time: List<String> = emptyList(),
    val precipitation: List<Double> = emptyList(),
)

@Serializable
private data class CurrentDto(
    val time: String,
    @SerialName("temperature_2m") val temp: Double,
    @SerialName("relative_humidity_2m") val humidity: Int,
    @SerialName("apparent_temperature") val apparentTemp: Double,
    @SerialName("dew_point_2m") val dewPoint: Double = 8.0,
    @SerialName("cloud_cover") val cloudCover: Int = 35,
    @SerialName("is_day") val isDay: Int,
    @SerialName("weather_code") val weatherCode: Int,
    @SerialName("wind_speed_10m") val windSpeed: Double,
    @SerialName("wind_direction_10m") val windDirection: Double = 0.0,
    @SerialName("wind_gusts_10m") val windGusts: Double = 0.0,
    @SerialName("surface_pressure") val surfacePressure: Double = 1013.0,
)

@Serializable
private data class HourlyDto(
    val time: List<String> = emptyList(),
    @SerialName("temperature_2m") val temp: List<Double> = emptyList(),
    @SerialName("apparent_temperature") val apparentTemp: List<Double> = emptyList(),
    @SerialName("relative_humidity_2m") val humidity: List<Int> = emptyList(),
    @SerialName("dew_point_2m") val dewPoint: List<Double> = emptyList(),
    @SerialName("cloud_cover") val cloudCover: List<Int> = emptyList(),
    @SerialName("precipitation_probability") val precipProb: List<Int> = emptyList(),
    val precipitation: List<Double> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int> = emptyList(),
    @SerialName("is_day") val isDay: List<Int> = emptyList(),
    val visibility: List<Double> = emptyList(),
    @SerialName("uv_index") val uvIndex: List<Double> = emptyList(),
    @SerialName("surface_pressure") val surfacePressure: List<Double> = emptyList(),
    @SerialName("wind_speed_10m") val windSpeed: List<Double> = emptyList(),
    @SerialName("wind_gusts_10m") val windGusts: List<Double> = emptyList(),
    @SerialName("wind_direction_10m") val windDirection: List<Double> = emptyList(),
)

@Serializable
private data class DailyDto(
    val time: List<String> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int> = emptyList(),
    @SerialName("temperature_2m_max") val tempMax: List<Double> = emptyList(),
    @SerialName("temperature_2m_min") val tempMin: List<Double> = emptyList(),
    val sunrise: List<String> = emptyList(),
    val sunset: List<String> = emptyList(),
    @SerialName("precipitation_probability_max") val precipProbMax: List<Int> = emptyList(),
    @SerialName("precipitation_sum") val precipSum: List<Double> = emptyList(),
    @SerialName("uv_index_max") val uvIndexMax: List<Double> = emptyList(),
    @SerialName("wind_speed_10m_max") val windSpeedMax: List<Double> = emptyList(),
    @SerialName("wind_gusts_10m_max") val windGustsMax: List<Double> = emptyList(),
    @SerialName("wind_direction_10m_dominant") val windDirectionDominant: List<Double> = emptyList(),
)

@Serializable
private data class AirQualityResponse(
    val current: AirQualityCurrentDto? = null,
    val hourly: AirQualityHourlyDto? = null,
)

@Serializable
private data class AirQualityCurrentDto(
    @SerialName("european_aqi") val europeanAqi: Int? = null,
    @SerialName("pm2_5") val pm25: Double? = null,
    val pm10: Double? = null,
    @SerialName("nitrogen_dioxide") val no2: Double? = null,
    @SerialName("alder_pollen") val alderPollen: Double? = null,
    @SerialName("birch_pollen") val birchPollen: Double? = null,
    @SerialName("olive_pollen") val olivePollen: Double? = null,
    @SerialName("grass_pollen") val grassPollen: Double? = null,
    @SerialName("mugwort_pollen") val mugwortPollen: Double? = null,
    @SerialName("ragweed_pollen") val ragweedPollen: Double? = null,
)

@Serializable
private data class AirQualityHourlyDto(
    val time: List<String> = emptyList(),
    @SerialName("alder_pollen") val alderPollen: List<Double?> = emptyList(),
    @SerialName("birch_pollen") val birchPollen: List<Double?> = emptyList(),
    @SerialName("grass_pollen") val grassPollen: List<Double?> = emptyList(),
    @SerialName("mugwort_pollen") val mugwortPollen: List<Double?> = emptyList(),
)

@Serializable
private data class HistoricalArchiveResponse(
    val daily: HistoricalDailyDto? = null,
)

@Serializable
private data class HistoricalDailyDto(
    @SerialName("temperature_2m_max") val tempMax: List<Double?> = emptyList(),
    @SerialName("temperature_2m_min") val tempMin: List<Double?> = emptyList(),
)
