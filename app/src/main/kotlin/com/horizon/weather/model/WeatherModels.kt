package com.horizon.weather.model

import kotlinx.serialization.Serializable
import java.time.LocalDate

enum class SeasonalEvent(val label: String) {
    NONE("Off"),
    CHRISTMAS("Christmas"),
    HALLOWEEN("Halloween"),
    EASTER("Easter");

    companion object {
        fun forDate(date: LocalDate = LocalDate.now()): SeasonalEvent {
            val month = date.monthValue
            val day = date.dayOfMonth
            if (month == 12 && day in 1..26) return CHRISTMAS
            if (month == 10 && day in 15..31) return HALLOWEEN
            val easter = computeEasterSunday(date.year)
            if (!date.isBefore(easter.minusDays(7)) && !date.isAfter(easter.plusDays(1))) {
                return EASTER
            }
            return NONE
        }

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
    MOSTLY_CLOUDY("Mostly Cloudy", "Cloudy"),
    SUNNY("Clear Sky", "Sunny"),
    GOLDEN_HOUR("Golden Hour", "Sunset"),
    RAINY("Light Rain", "Rainy"),
    THUNDERSTORM("Thunderstorms", "Storm"),
    SNOWY("Snow Flurries", "Snowy"),
    FOGGY("Foggy", "Fog"),
    CLEAR_NIGHT("Clear Night", "Night"),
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
    val uvIndex: Float,
    val visibilityKm: Int,
    val sunriseLabel: String = "6:12 am",
    val sunsetLabel: String = "6:48 pm",
    val daylightProgress: Float = 0.68f,
    val moonPhaseName: String = "Waxing Gibbous",
    val moonIllumination: Int = 74,
    val aqiEuropean: Int = 24,
    val aqiLabel: String = "Good",
    val pm25: Float = 6.2f,
    val pollenLevel: String = "Low",
    val pollen: PollenBreakdown = PollenBreakdown(),
    val alert: WeatherAlert? = null,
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
