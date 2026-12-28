package com.depthclock.wallpaper.data.weather

import com.depthclock.wallpaper.data.local.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Free, keyless weather & city search client backed by Open-Meteo with 45-minute local caching.
 * Fails gracefully when offline, returning the last cached snapshot if available.
 */
class OpenMeteoClient(
    private val settingsStore: SettingsStore
) {
    suspend fun getWeather(forceRefresh: Boolean = false): WeatherSnapshot? {
        val settings = settingsStore.settingsFlow.first()
        val now = System.currentTimeMillis()
        val cachedTemp = settings.weatherCachedTempC
        val cachedCode = settings.weatherCachedCode

        if (!forceRefresh && cachedTemp != null && cachedCode != null &&
            (now - settings.weatherCachedAtMs) < CACHE_TTL_MS
        ) {
            return WeatherSnapshot(
                temperatureC = cachedTemp,
                weatherCode = cachedCode,
                cityName = settings.weatherCity,
                fetchedAtMs = settings.weatherCachedAtMs
            )
        }

        val fetched = withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=${settings.weatherLat}&longitude=${settings.weatherLon}" +
                    "&current=temperature_2m,weather_code"
                val body = httpGet(url)
                OpenMeteoParser.parseForecast(body, settings.weatherCity, now)
            }.getOrNull()
        }

        if (fetched != null) {
            settingsStore.cacheWeather(fetched.temperatureC, fetched.weatherCode, now)
            return fetched
        }

        return if (cachedTemp != null && cachedCode != null) {
            WeatherSnapshot(
                temperatureC = cachedTemp,
                weatherCode = cachedCode,
                cityName = settings.weatherCity,
                fetchedAtMs = settings.weatherCachedAtMs
            )
        } else {
            null
        }
    }

    suspend fun searchCities(query: String): List<CitySearchResult> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()
        return withContext(Dispatchers.IO) {
            runCatching {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=6&language=en&format=json"
                val body = httpGet(url)
                OpenMeteoParser.parseGeocoding(body)
            }.getOrDefault(emptyList())
        }
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 6_000
            setRequestProperty("Accept", "application/json")
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                ""
            }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val CACHE_TTL_MS = 45L * 60L * 1000L // 45 minutes
    }
}
