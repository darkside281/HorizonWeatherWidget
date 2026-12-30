package com.horizon.weather.model

import kotlinx.serialization.Serializable
import java.time.LocalDate

enum class HolidayCategory(val label: String, val examples: String) {
    CHRISTIAN("Christian", "Christmas, Easter"),
    HINDU_SIKH("Hindu & Sikh", "Diwali, Holi"),
    ISLAMIC("Islamic", "Eid al-Fitr, Eid al-Adha"),
    JEWISH("Jewish", "Hanukkah"),
    BUDDHIST("Buddhist", "Vesak"),
    EAST_ASIAN("East Asian", "Lunar New Year"),
    SEASONAL("Seasonal & Nature", "New Year, Blossoms, Midsummer"),
    CULTURAL("Cultural & Fun", "Valentine's, St. Patrick's, Halloween, Bonfire");
}

enum class SeasonalEvent(val label: String, val category: HolidayCategory?) {
    NONE("Off", null),
    CHRISTMAS("Christmas", HolidayCategory.CHRISTIAN),
    EASTER("Easter", HolidayCategory.CHRISTIAN),
    DIWALI("Diwali", HolidayCategory.HINDU_SIKH),
    HOLI("Holi", HolidayCategory.HINDU_SIKH),
    EID("Eid", HolidayCategory.ISLAMIC),
    HANUKKAH("Hanukkah", HolidayCategory.JEWISH),
    VESAK("Vesak", HolidayCategory.BUDDHIST),
    LUNAR_NEW_YEAR("Lunar NY", HolidayCategory.EAST_ASIAN),
    NEW_YEARS("New Year", HolidayCategory.SEASONAL),
    SPRING_BLOSSOMS("Blossoms", HolidayCategory.SEASONAL),
    MIDSUMMER("Midsummer", HolidayCategory.SEASONAL),
    VALENTINES("Valentine's", HolidayCategory.CULTURAL),
    ST_PATRICKS("St. Patrick's", HolidayCategory.CULTURAL),
    HALLOWEEN("Halloween", HolidayCategory.CULTURAL),
    BONFIRE_NIGHT("Bonfire", HolidayCategory.CULTURAL);

    companion object {
        fun forDate(
            date: LocalDate = LocalDate.now(),
            enabledCategories: Set<HolidayCategory> = HolidayCategory.entries.toSet(),
        ): SeasonalEvent {
            fun enabled(cat: HolidayCategory): Boolean = cat in enabledCategories
            val year = date.year
            val month = date.monthValue
            val day = date.dayOfMonth

            // Short, specific festival windows first so they aren't overshadowed by multi-week seasons
            if (enabled(HolidayCategory.SEASONAL) && ((month == 12 && day == 31) || (month == 1 && day == 1))) {
                return NEW_YEARS
            }
            if (enabled(HolidayCategory.EAST_ASIAN) && isWithinWindow(date, lunarNewYearDates[year], -1, 5)) {
                return LUNAR_NEW_YEAR
            }
            if (enabled(HolidayCategory.ISLAMIC) && (
                eidFitrDates.any { isWithinWindow(date, it, 0, 2) } ||
                    eidAdhaDates.any { isWithinWindow(date, it, 0, 2) }
                )
            ) {
                return EID
            }
            if (enabled(HolidayCategory.HINDU_SIKH) && isWithinWindow(date, holiDates[year], -1, 1)) {
                return HOLI
            }
            if (enabled(HolidayCategory.BUDDHIST) && isWithinWindow(date, vesakDates[year], -1, 1)) {
                return VESAK
            }
            if (enabled(HolidayCategory.HINDU_SIKH) && isWithinWindow(date, diwaliDates[year], -2, 2)) {
                return DIWALI
            }
            if (enabled(HolidayCategory.JEWISH) && isWithinWindow(date, hanukkahDates[year], 0, 7)) {
                return HANUKKAH
            }
            if (enabled(HolidayCategory.CULTURAL) && month == 2 && day in 13..15) return VALENTINES
            if (enabled(HolidayCategory.CULTURAL) && month == 3 && day in 16..18) return ST_PATRICKS
            if (enabled(HolidayCategory.SEASONAL) && month == 6 && day in 20..22) return MIDSUMMER
            if (enabled(HolidayCategory.CULTURAL) && month == 11 && day in 4..6) return BONFIRE_NIGHT
            if (enabled(HolidayCategory.CHRISTIAN)) {
                val easter = computeEasterSunday(year)
                if (!date.isBefore(easter.minusDays(7)) && !date.isAfter(easter.plusDays(1))) {
                    return EASTER
                }
            }
            // Broader multi-week seasonal windows
            if (enabled(HolidayCategory.CHRISTIAN) && month == 12 && day in 1..26) return CHRISTMAS
            if (enabled(HolidayCategory.CULTURAL) && month == 10 && day in 15..31) return HALLOWEEN
            if (enabled(HolidayCategory.SEASONAL) && ((month == 4 && day >= 20) || (month == 5 && day <= 10))) {
                return SPRING_BLOSSOMS
            }
            return NONE
        }

        private fun isWithinWindow(date: LocalDate, anchor: LocalDate?, daysBefore: Long, daysAfter: Long): Boolean {
            if (anchor == null) return false
            return !date.isBefore(anchor.plusDays(daysBefore)) && !date.isAfter(anchor.plusDays(daysAfter))
        }

        // Exact 2025-2040 offline lunar/lunisolar calendar lookup tables
        private val lunarNewYearDates = mapOf(
            2025 to LocalDate.of(2025, 1, 29), 2026 to LocalDate.of(2026, 2, 17),
            2027 to LocalDate.of(2027, 2, 6), 2028 to LocalDate.of(2028, 1, 26),
            2029 to LocalDate.of(2029, 2, 13), 2030 to LocalDate.of(2030, 2, 3),
            2031 to LocalDate.of(2031, 1, 23), 2032 to LocalDate.of(2032, 2, 11),
            2033 to LocalDate.of(2033, 1, 31), 2034 to LocalDate.of(2034, 2, 19),
            2035 to LocalDate.of(2035, 2, 8), 2036 to LocalDate.of(2036, 1, 28),
            2037 to LocalDate.of(2037, 2, 15), 2038 to LocalDate.of(2038, 2, 4),
            2039 to LocalDate.of(2039, 1, 24), 2040 to LocalDate.of(2040, 2, 12),
        )

        private val holiDates = mapOf(
            2025 to LocalDate.of(2025, 3, 14), 2026 to LocalDate.of(2026, 3, 4),
            2027 to LocalDate.of(2027, 3, 22), 2028 to LocalDate.of(2028, 3, 11),
            2029 to LocalDate.of(2029, 3, 1), 2030 to LocalDate.of(2030, 3, 20),
            2031 to LocalDate.of(2031, 3, 9), 2032 to LocalDate.of(2032, 3, 27),
            2033 to LocalDate.of(2033, 3, 16), 2034 to LocalDate.of(2034, 3, 5),
            2035 to LocalDate.of(2035, 3, 24), 2036 to LocalDate.of(2036, 3, 13),
            2037 to LocalDate.of(2037, 3, 2), 2038 to LocalDate.of(2038, 3, 21),
            2039 to LocalDate.of(2039, 3, 10), 2040 to LocalDate.of(2040, 3, 29),
        )

        private val vesakDates = mapOf(
            2025 to LocalDate.of(2025, 5, 12), 2026 to LocalDate.of(2026, 5, 31),
            2027 to LocalDate.of(2027, 5, 20), 2028 to LocalDate.of(2028, 5, 9),
            2029 to LocalDate.of(2029, 5, 27), 2030 to LocalDate.of(2030, 5, 17),
            2031 to LocalDate.of(2031, 5, 6), 2032 to LocalDate.of(2032, 5, 24),
            2033 to LocalDate.of(2033, 5, 13), 2034 to LocalDate.of(2034, 5, 2),
            2035 to LocalDate.of(2035, 5, 22), 2036 to LocalDate.of(2036, 5, 10),
            2037 to LocalDate.of(2037, 5, 29), 2038 to LocalDate.of(2038, 5, 18),
            2039 to LocalDate.of(2039, 5, 7), 2040 to LocalDate.of(2040, 5, 26),
        )

        private val diwaliDates = mapOf(
            2025 to LocalDate.of(2025, 10, 20), 2026 to LocalDate.of(2026, 11, 8),
            2027 to LocalDate.of(2027, 10, 29), 2028 to LocalDate.of(2028, 10, 17),
            2029 to LocalDate.of(2029, 11, 5), 2030 to LocalDate.of(2030, 10, 26),
            2031 to LocalDate.of(2031, 11, 14), 2032 to LocalDate.of(2032, 11, 2),
            2033 to LocalDate.of(2033, 10, 22), 2034 to LocalDate.of(2034, 11, 10),
            2035 to LocalDate.of(2035, 10, 30), 2036 to LocalDate.of(2036, 10, 19),
            2037 to LocalDate.of(2037, 11, 7), 2038 to LocalDate.of(2038, 10, 27),
            2039 to LocalDate.of(2039, 10, 17), 2040 to LocalDate.of(2040, 11, 4),
        )

        private val hanukkahDates = mapOf(
            2025 to LocalDate.of(2025, 12, 15), 2026 to LocalDate.of(2026, 12, 5),
            2027 to LocalDate.of(2027, 12, 25), 2028 to LocalDate.of(2028, 12, 13),
            2029 to LocalDate.of(2029, 12, 2), 2030 to LocalDate.of(2030, 12, 21),
            2031 to LocalDate.of(2031, 12, 10), 2032 to LocalDate.of(2032, 11, 28),
            2033 to LocalDate.of(2033, 12, 17), 2034 to LocalDate.of(2034, 12, 7),
            2035 to LocalDate.of(2035, 12, 26), 2036 to LocalDate.of(2036, 12, 14),
            2037 to LocalDate.of(2037, 12, 3), 2038 to LocalDate.of(2038, 12, 22),
            2039 to LocalDate.of(2039, 12, 12), 2040 to LocalDate.of(2040, 11, 30),
        )

        private val eidFitrDates = listOf(
            LocalDate.of(2025, 3, 30), LocalDate.of(2026, 3, 20), LocalDate.of(2027, 3, 9),
            LocalDate.of(2028, 2, 26), LocalDate.of(2029, 2, 14), LocalDate.of(2030, 2, 4),
            LocalDate.of(2031, 1, 24), LocalDate.of(2032, 1, 14), LocalDate.of(2033, 1, 2),
            LocalDate.of(2033, 12, 22), LocalDate.of(2034, 12, 12), LocalDate.of(2035, 12, 1),
            LocalDate.of(2036, 11, 19), LocalDate.of(2037, 11, 9), LocalDate.of(2038, 10, 29),
            LocalDate.of(2039, 10, 19), LocalDate.of(2040, 10, 7),
        )

        private val eidAdhaDates = listOf(
            LocalDate.of(2025, 6, 6), LocalDate.of(2026, 5, 27), LocalDate.of(2027, 5, 16),
            LocalDate.of(2028, 5, 5), LocalDate.of(2029, 4, 24), LocalDate.of(2030, 4, 13),
            LocalDate.of(2031, 4, 2), LocalDate.of(2032, 3, 22), LocalDate.of(2033, 3, 11),
            LocalDate.of(2034, 3, 1), LocalDate.of(2035, 2, 18), LocalDate.of(2036, 2, 7),
            LocalDate.of(2037, 1, 27), LocalDate.of(2038, 1, 16), LocalDate.of(2039, 1, 6),
            LocalDate.of(2039, 12, 26), LocalDate.of(2040, 12, 14),
        )

        private fun computeEasterSunday(year: Int): LocalDate {
            val a = year % 19
            val b = year / 100
            val c = year % 100
            val d = b / 4
            val e = b % 4
            val f = (b + 8) / 25
            val g = (b - f + 1) / 3
            val h = (19 * a + b - d - g + 15) % 30
            val i = c / 4
            val k = c % 4
            val l = (32 + 2 * e + 2 * i - h - k) % 7
            val m = (a + 11 * h + 22 * l) / 451
            val month = (h + l - 7 * m + 114) / 31
            val day = ((h + l - 7 * m + 114) % 31) + 1
            return LocalDate.of(year, month, day)
        }
    }
}

@Serializable
enum class WeatherCondition(val label: String, val shortLabel: String) {
    SUNNY("Clear Sky", "Sunny"),
    PARTLY_CLOUDY("Partly Cloudy", "Pt Cloudy"),
    MOSTLY_CLOUDY("Mostly Cloudy", "Cloudy"),
    OVERCAST("Overcast", "Overcast"),
    GOLDEN_HOUR("Golden Hour", "Sunset"),
    DRIZZLE("Drizzle", "Drizzle"),
    LIGHT_RAIN("Light Rain", "Lt Rain"),
    RAINY("Rain", "Rainy"),
    SLEET("Sleet & Freezing Rain", "Sleet"),
    THUNDERSTORM("Thunderstorms", "Storm"),
    HAIL("Hailstorm", "Hail"),
    SNOWY("Snow Flurries", "Snowy"),
    HEAVY_SNOW("Heavy Snow", "Blizzard"),
    FOGGY("Foggy", "Fog"),
    CLEAR_NIGHT("Clear Night", "Night"),
}

@Serializable
enum class WeatherCardId(val label: String, val subtitle: String) {
    WEATHER_BRIEF("Weather Brief", "One-line summary & expandable bullets"),
    HOURLY_FORECAST("Hourly Forecast", "Next hours curve & 7-day breakdown"),
    TODAYS_TEMP("Today's Temperature", "Warmer or cooler vs. yesterday"),
    HISTORICAL_DAY("On This Day Last Year", "Historical high & low comparison"),
    OUTDOOR_COMFORT("Outdoor & Comfort", "Umbrella, Stargazing, Running, Laundry & Driving"),
    WIND_FORECAST("Wind: Next Hour", "Compass, blowing direction & strength scale"),
    DAILY_FORECAST("10-Day Forecast", "Daily highs, lows, rain & wind"),
    WEEKEND_OUTLOOK("This Weekend", "Friday–Sunday outlook & best day pick"),
    PRECIPITATION("Precipitation & Rain Timing", "Hourly mm bars & umbrella timing"),
    LIVE_RADAR("Live Weather Radar", "Interactive map layers & full-screen view"),
    AIR_QUALITY("Air Quality & Pollen", "Plain-English dust, fumes & pollen levels"),
    SUN_MOON("Sun & Moon", "Daylight/night arcs & 28-day lunar calendar"),
    DETAIL_TILES("Detail Tiles Grid", "UV, Humidity, Wind, Dew Point, Pressure & Visibility");

    companion object {
        val defaultOrder: List<WeatherCardId> = entries.toList()
    }
}

@Serializable
enum class DetailTileId(val label: String) {
    UV_INDEX("UV Index"),
    HUMIDITY("Humidity"),
    WIND("Wind Compass"),
    DEW_POINT("Dew Point"),
    PRESSURE("Pressure"),
    VISIBILITY("Visibility");

    companion object {
        val defaultOrder: List<DetailTileId> = entries.toList()
    }
}

@Serializable
enum class OutdoorTileId(val label: String) {
    UMBRELLA("Umbrella"),
    STARGAZING("Stargazing"),
    RUNNING("Running"),
    LAUNDRY("Laundry"),
    DRIVING("Driving");

    companion object {
        val defaultOrder: List<OutdoorTileId> = entries.toList()
    }
}

@Serializable
enum class AlertSeverity(val label: String) {
    YELLOW("Yellow Warning"),
    AMBER("Amber Warning"),
    RED("Red Warning"),
}

@Serializable
data class WeatherAlert(
    val severity: AlertSeverity,
    val title: String,
    val description: String,
    val validUntil: String,
)

@Serializable
data class SavedLocation(
    val name: String,
    val region: String,
    val latitude: Double,
    val longitude: Double,
)

@Serializable
data class HourlyPoint(
    val timeLabel: String,
    val tempC: Int,
    val condition: WeatherCondition,
    val precipChance: Int,
    val precipMm: Float,
    val isSunset: Boolean = false,
    val isSunrise: Boolean = false,
    val dayOffset: Int = 0,
    val feelsLikeC: Int = tempC,
    val humidity: Int = 60,
    val windKmh: Int = 10,
    val windGustsKmh: Int = 16,
    val windCompass: String = "SW",
    val windDirectionDeg: Int = 225,
    val uvIndex: Float = 0f,
    val dewPointC: Int = 6,
    val cloudCoverPct: Int = 35,
    val visibilityKm: Int = 16,
    val pressureHpa: Int = 1014,
)

@Serializable
data class HourlyPollenPoint(
    val timeLabel: String,
    val dayOffset: Int = 0,
    val treeGrains: Int = 0,
    val grassGrains: Int = 0,
    val weedGrains: Int = 0,
)

@Serializable
data class DailyPoint(
    val dayLabel: String,
    val condition: WeatherCondition,
    val lowC: Int,
    val highC: Int,
    val precipChance: Int,
    val windKmh: Int = 14,
    val windCompass: String = "SW",
    val precipMm: Float = 0f,
    val uvMax: Float = 2f,
    val windGustsKmh: Int = 20,
    val sunriseLabel: String = "",
    val sunsetLabel: String = "",
)

@Serializable
data class PollenBreakdown(
    val treeLevel: String = "Low",
    val treeGrains: Int = 8,
    val grassLevel: String = "Low",
    val grassGrains: Int = 6,
    val weedLevel: String = "Low",
    val weedGrains: Int = 3,
)

@Serializable
data class MinutelyRainPoint(
    val label: String,
    val precipMm: Float,
)

@Serializable
data class WeatherSnapshot(
    val locationName: String,
    val region: String,
    val latitude: Double = 35.0116,
    val longitude: Double = 135.7681,
    val tempC: Int,
    val feelsLikeC: Int,
    val highC: Int,
    val lowC: Int,
    val condition: WeatherCondition,
    val isDay: Boolean = true,
    val headline: String,
    val humidity: Int,
    val windKmh: Int,
    val windGustsKmh: Int = 22,
    val windDirectionDeg: Int = 225,
    val windCompass: String = "SW",
    val pressureHpa: Int = 1014,
    val pressureTrend: String = "Steady",
    val dewPointC: Int = 8,
    val cloudCoverPct: Int = 35,
    val yesterdayTempDiffC: Int? = null,
    val uvIndex: Float,
    val uvPeakLabel: String = "",
    val uvSafetyAdvice: String = "",
    val visibilityKm: Int,
    val sunriseLabel: String = "6:12 am",
    val sunsetLabel: String = "6:48 pm",
    val daylightProgress: Float = 0.68f,
    val moonPhaseName: String = "Waxing Gibbous",
    val moonIllumination: Int = 74,
    val aqiEuropean: Int = 24,
    val aqiLabel: String = "Good",
    val pm25: Float = 6.2f,
    val pm10: Float = 12.0f,
    val no2: Float = 18.0f,
    val pollenLevel: String = "Low",
    val pollen: PollenBreakdown = PollenBreakdown(),
    val hourlyPollen: List<HourlyPollenPoint> = emptyList(),
    val lastYearYear: Int? = null,
    val lastYearLowC: Int? = null,
    val lastYearHighC: Int? = null,
    val alert: WeatherAlert? = null,
    val minutelyRain: List<MinutelyRainPoint> = emptyList(),
    val hourly: List<HourlyPoint>,
    val daily: List<DailyPoint>,
    val isDemo: Boolean = false,
    val updatedLabel: String = "Just now",
)

enum class TempUnit(val symbol: String) {
    CELSIUS("°C"),
    FAHRENHEIT("°F"),
}

enum class WindUnit(val speedLabel: String, val distLabel: String) {
    KMH("km/h", "km"),
    MPH("mph", "mi"),
}

fun Int.formatTemp(unit: TempUnit): Int = when (unit) {
    TempUnit.CELSIUS -> this
    TempUnit.FAHRENHEIT -> ((this * 9.0 / 5.0) + 32.0).toInt()
}

fun Int.formatWind(unit: WindUnit): Int = when (unit) {
    WindUnit.KMH -> this
    WindUnit.MPH -> (this * 0.621371).toInt()
}

fun Int.formatVisibility(unit: WindUnit): Int = when (unit) {
    WindUnit.KMH -> this
    WindUnit.MPH -> (this * 0.621371).toInt().coerceAtLeast(1)
}

fun degreesToCompass(deg: Int): String {
    val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val index = (((deg % 360) + 360) % 360 + 22) / 45 % 8
    return dirs[index]
}

fun computeMoonPhaseForDate(date: LocalDate): Pair<String, Int> {
    val knownNewMoon = LocalDate.of(2000, 1, 6)
    val daysSince = java.time.temporal.ChronoUnit.DAYS.between(knownNewMoon, date).toDouble()
    val synodicMonth = 29.53058867
    val cycle = ((daysSince % synodicMonth) + synodicMonth) % synodicMonth
    val phaseFraction = cycle / synodicMonth
    val illumination = ((1.0 - kotlin.math.cos(phaseFraction * 2.0 * kotlin.math.PI)) / 2.0 * 100.0)
        .toInt()
        .coerceIn(0, 100)
    val name = when {
        phaseFraction < 0.03 || phaseFraction >= 0.97 -> "New Moon"
        phaseFraction < 0.22 -> "Waxing Crescent"
        phaseFraction < 0.28 -> "First Quarter"
        phaseFraction < 0.47 -> "Waxing Gibbous"
        phaseFraction < 0.53 -> "Full Moon"
        phaseFraction < 0.72 -> "Waning Gibbous"
        phaseFraction < 0.78 -> "Last Quarter"
        else -> "Waning Crescent"
    }
    return name to illumination
}
