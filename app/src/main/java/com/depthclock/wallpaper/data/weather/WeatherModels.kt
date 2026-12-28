package com.depthclock.wallpaper.data.weather

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

@Serializable
data class WeatherSnapshot(
    val temperatureC: Double,
    val weatherCode: Int,
    val cityName: String,
    val fetchedAtMs: Long
) {
    fun formatTemperature(useFahrenheit: Boolean): String {
        val value = if (useFahrenheit) temperatureC * 9.0 / 5.0 + 32.0 else temperatureC
        val unit = if (useFahrenheit) "°F" else "°C"
        return "${value.roundToInt()}$unit"
    }

    fun conditionLabel(): String = wmoCodeToLabel(weatherCode)

    fun compactDisplay(useFahrenheit: Boolean): String =
        "${wmoCodeToGlyph(weatherCode)} ${formatTemperature(useFahrenheit)}"

    companion object {
        fun wmoCodeToLabel(code: Int): String = when (code) {
            0 -> "Clear"
            1, 2 -> "Partly Cloudy"
            3 -> "Overcast"
            45, 48 -> "Fog"
            51, 53, 55, 56, 57 -> "Drizzle"
            61, 63, 65, 66, 67, 80, 81, 82 -> "Rain"
            71, 73, 75, 77, 85, 86 -> "Snow"
            95, 96, 99 -> "Storm"
            else -> "Clear"
        }

        fun wmoCodeToGlyph(code: Int): String = when (code) {
            0 -> "☀"
            1, 2 -> "⛅"
            3 -> "☁"
            45, 48 -> "🌫"
            51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> "🌧"
            71, 73, 75, 77, 85, 86 -> "❄"
            95, 96, 99 -> "⛈"
            else -> "☀"
        }
    }
}

@Serializable
data class CitySearchResult(
    val name: String,
    val country: String = "",
    val admin1: String = "",
    val latitude: Double,
    val longitude: Double
) {
    val displayLabel: String
        get() = listOf(name, admin1, country).filter { it.isNotBlank() }.joinToString(", ")
}

@Serializable
internal data class OpenMeteoForecastResponse(
    val current: OpenMeteoCurrent? = null
)

@Serializable
internal data class OpenMeteoCurrent(
    @SerialName("temperature_2m") val temperature2m: Double,
    @SerialName("weather_code") val weatherCode: Int
)

@Serializable
internal data class OpenMeteoGeocodingResponse(
    val results: List<CitySearchResult> = emptyList()
)

object OpenMeteoParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseForecast(body: String, cityName: String, nowMs: Long): WeatherSnapshot? {
        val parsed = runCatching { json.decodeFromString<OpenMeteoForecastResponse>(body) }.getOrNull()
        val current = parsed?.current ?: return null
        return WeatherSnapshot(
            temperatureC = current.temperature2m,
            weatherCode = current.weatherCode,
            cityName = cityName,
            fetchedAtMs = nowMs
        )
    }

    fun parseGeocoding(body: String): List<CitySearchResult> {
        val parsed = runCatching { json.decodeFromString<OpenMeteoGeocodingResponse>(body) }.getOrNull()
        return parsed?.results.orEmpty()
    }
}
