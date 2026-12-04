package com.horizon.weather.data

import com.horizon.weather.model.AlertSeverity
import com.horizon.weather.model.DailyPoint
import com.horizon.weather.model.HourlyPoint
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
            append("&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m,wind_direction_10m,wind_gusts_10m,surface_pressure")
            append("&hourly=temperature_2m,precipitation_probability,precipitation,weather_code,is_day,visibility,uv_index")
            append("&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max,precipitation_sum,uv_index_max,wind_speed_10m_max,wind_gusts_10m_max,wind_direction_10m_dominant")
            append("&timezone=auto&forecast_days=10")
        }
        val body = httpGet(forecastUrl)
        val dto = json.decodeFromString<ForecastResponse>(body)

        // Fetch Air Quality & Pollen (Tree, Grass, Weed) in best-effort mode
        val aqDto = runCatching {
            val aqUrl = "https://air-quality-api.open-meteo.com/v1/air-quality" +
                "?latitude=${location.latitude}&longitude=${location.longitude}" +
                "&current=european_aqi,pm2_5,alder_pollen,birch_pollen,olive_pollen,grass_pollen,mugwort_pollen,ragweed_pollen"
            json.decodeFromString<AirQualityResponse>(httpGet(aqUrl))
        }.getOrNull()

        val currentTime = runCatching { LocalDateTime.parse(dto.current.time) }.getOrNull()
        val sunriseTime = dto.daily.sunrise.firstOrNull()?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        val sunsetTime = dto.daily.sunset.firstOrNull()?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
        val isGoldenHour = currentTime != null && sunsetTime != null &&
            abs(Duration.between(currentTime, sunsetTime).toMinutes()) <= 50

        val currentCondition = mapWmoCode(
            code = dto.current.weatherCode,
            isDay = dto.current.isDay == 1,
            isGoldenHour = isGoldenHour,
        )

        val highC = dto.daily.tempMax.firstOrNull()?.roundToInt() ?: dto.current.temp.roundToInt()
        val lowC = dto.daily.tempMin.firstOrNull()?.roundToInt() ?: dto.current.temp.roundToInt()

        val startIndex = dto.hourly.time.indexOfFirst { it >= dto.current.time }.coerceAtLeast(0)
        val rawHours = (startIndex until (startIndex + 48).coerceAtMost(dto.hourly.time.size)).map { i ->
            val dt = runCatching { LocalDateTime.parse(dto.hourly.time[i]) }.getOrNull()
            val label = dt?.format(DateTimeFormatter.ofPattern("h a", Locale.US))?.lowercase() ?: dto.hourly.time[i]
            val cond = mapWmoCode(
                code = dto.hourly.weatherCode.getOrElse(i) { 0 },
                isDay = dto.hourly.isDay.getOrElse(i) { 1 } == 1,
                isGoldenHour = false,
            )
            val point = HourlyPoint(
                timeLabel = if (i == startIndex) "Now" else label,
                tempC = dto.hourly.temp.getOrElse(i) { dto.current.temp }.roundToInt(),
                condition = cond,
                precipChance = dto.hourly.precipProb.getOrElse(i) { 0 },
                precipMm = dto.hourly.precipitation.getOrElse(i) { 0.0 }.toFloat(),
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
        val dailyList = dto.daily.time.indices.map { i ->
            val date = runCatching { LocalDate.parse(dto.daily.time[i]) }.getOrNull()
            val dayName = when (i) {
                0 -> "Today"
                else -> date?.dayOfWeek?.getDisplayName(TextStyle.SHORT, Locale.US) ?: "Day ${i + 1}"
            }
            val windDir = dto.daily.windDirectionDominant.getOrElse(i) { 225.0 }.roundToInt()
            val daySunrise = dto.daily.sunrise.getOrNull(i)?.let {
                runCatching { LocalDateTime.parse(it).format(dailyTimeFmt).lowercase() }.getOrNull()
            }.orEmpty()
            val daySunset = dto.daily.sunset.getOrNull(i)?.let {
                runCatching { LocalDateTime.parse(it).format(dailyTimeFmt).lowercase() }.getOrNull()
            }.orEmpty()
            DailyPoint(
                dayLabel = dayName,
                condition = mapWmoCode(dto.daily.weatherCode.getOrElse(i) { 0 }, isDay = true, isGoldenHour = false),
                lowC = dto.daily.tempMin.getOrElse(i) { 0.0 }.roundToInt(),
                highC = dto.daily.tempMax.getOrElse(i) { 0.0 }.roundToInt(),
                precipChance = dto.daily.precipProbMax.getOrElse(i) { 0 },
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

        val alert = deriveWeatherAlert(
            condition = currentCondition,
            gustsKmh = gustsKmh,
            tempC = dto.current.temp.roundToInt(),
            maxHourlyMm = mergedHours.take(6).maxOfOrNull { it.precipMm } ?: 0f,
        )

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
            uvIndex = uvIndex,
            visibilityKm = visibilityKm,
            sunriseLabel = sunriseLabel,
            sunsetLabel = sunsetLabel,
            daylightProgress = daylightProgress,
            moonPhaseName = moonName,
            moonIllumination = moonIllum,
            aqiEuropean = aqi,
            aqiLabel = aqiLabel,
            pm25 = pm25,
            pollenLevel = pollenLevel,
            pollen = pollen,
            alert = alert,
            hourly = mergedHours.take(18),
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
        gustsKmh: Int,
        tempC: Int,
        maxHourlyMm: Float,
    ): WeatherAlert? = when {
        condition == WeatherCondition.THUNDERSTORM -> WeatherAlert(
            severity = AlertSeverity.AMBER,
            title = "Amber Thunderstorm Warning",
            description = "Active thunderstorms with gusts up to $gustsKmh km/h and heavy downpours expected.",
            validUntil = "Next 6 hours",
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
        condition == WeatherCondition.SNOWY && tempC <= 0 -> WeatherAlert(
            severity = AlertSeverity.YELLOW,
            title = "Yellow Snow & Ice Advisory",
            description = "Freezing conditions ($tempC°C) with snow flurries may create slippery surfaces.",
            validUntil = "Overnight",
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
        0, 1 -> when {
            isGoldenHour -> WeatherCondition.GOLDEN_HOUR
            isDay -> WeatherCondition.SUNNY
            else -> WeatherCondition.CLEAR_NIGHT
        }
        2, 3 -> if (!isDay && code == 2) WeatherCondition.CLEAR_NIGHT else WeatherCondition.MOSTLY_CLOUDY
        45, 48 -> WeatherCondition.FOGGY
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> WeatherCondition.RAINY
        71, 73, 75, 77, 85, 86 -> WeatherCondition.SNOWY
        95, 96, 99 -> WeatherCondition.THUNDERSTORM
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
    val hourly: HourlyDto,
    val daily: DailyDto,
)

@Serializable
private data class CurrentDto(
    val time: String,
    @SerialName("temperature_2m") val temp: Double,
    @SerialName("relative_humidity_2m") val humidity: Int,
    @SerialName("apparent_temperature") val apparentTemp: Double,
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
    @SerialName("precipitation_probability") val precipProb: List<Int> = emptyList(),
    val precipitation: List<Double> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int> = emptyList(),
    @SerialName("is_day") val isDay: List<Int> = emptyList(),
    val visibility: List<Double> = emptyList(),
    @SerialName("uv_index") val uvIndex: List<Double> = emptyList(),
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
)

@Serializable
private data class AirQualityCurrentDto(
    @SerialName("european_aqi") val europeanAqi: Int? = null,
    @SerialName("pm2_5") val pm25: Double? = null,
    @SerialName("alder_pollen") val alderPollen: Double? = null,
    @SerialName("birch_pollen") val birchPollen: Double? = null,
    @SerialName("olive_pollen") val olivePollen: Double? = null,
    @SerialName("grass_pollen") val grassPollen: Double? = null,
    @SerialName("mugwort_pollen") val mugwortPollen: Double? = null,
    @SerialName("ragweed_pollen") val ragweedPollen: Double? = null,
)
