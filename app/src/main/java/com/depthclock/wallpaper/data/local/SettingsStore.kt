package com.depthclock.wallpaper.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.depthclock.wallpaper.domain.model.FpsMode
import com.depthclock.wallpaper.domain.model.StarterPresets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.depthClockDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "depth_clock_settings"
)

data class AppSettings(
    val activePresetId: String = StarterPresets.mountainDusk().id,
    val fpsMode: FpsMode = FpsMode.ADAPTIVE,
    val weatherCity: String = "London",
    val weatherLat: Double = 51.5072,
    val weatherLon: Double = -0.1276,
    val weatherUseFahrenheit: Boolean = false,
    val weatherCachedTempC: Double? = null,
    val weatherCachedCode: Int? = null,
    val weatherCachedAtMs: Long = 0L,
    val followSystemTheme: Boolean = false
)

class SettingsStore(context: Context) {
    private val dataStore = context.applicationContext.depthClockDataStore

    private object Keys {
        val ACTIVE_PRESET_ID = stringPreferencesKey("active_preset_id")
        val FPS_MODE = stringPreferencesKey("fps_mode")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val WEATHER_LAT = doublePreferencesKey("weather_lat")
        val WEATHER_LON = doublePreferencesKey("weather_lon")
        val WEATHER_FAHRENHEIT = booleanPreferencesKey("weather_fahrenheit")
        val WEATHER_TEMP_C = doublePreferencesKey("weather_temp_c")
        val WEATHER_CODE = longPreferencesKey("weather_code")
        val WEATHER_CACHED_AT = longPreferencesKey("weather_cached_at")
        val FOLLOW_SYSTEM_THEME = booleanPreferencesKey("follow_system_theme")
    }

    val settingsFlow: Flow<AppSettings> = dataStore.data.map { prefs ->
        val fpsModeName = prefs[Keys.FPS_MODE] ?: FpsMode.ADAPTIVE.name
        val fpsMode = runCatching { FpsMode.valueOf(fpsModeName) }.getOrDefault(FpsMode.ADAPTIVE)
        AppSettings(
            activePresetId = prefs[Keys.ACTIVE_PRESET_ID] ?: StarterPresets.mountainDusk().id,
            fpsMode = fpsMode,
            weatherCity = prefs[Keys.WEATHER_CITY] ?: "London",
            weatherLat = prefs[Keys.WEATHER_LAT] ?: 51.5072,
            weatherLon = prefs[Keys.WEATHER_LON] ?: -0.1276,
            weatherUseFahrenheit = prefs[Keys.WEATHER_FAHRENHEIT] ?: false,
            weatherCachedTempC = prefs[Keys.WEATHER_TEMP_C],
            weatherCachedCode = prefs[Keys.WEATHER_CODE]?.toInt(),
            weatherCachedAtMs = prefs[Keys.WEATHER_CACHED_AT] ?: 0L,
            followSystemTheme = prefs[Keys.FOLLOW_SYSTEM_THEME] ?: false
        )
    }

    suspend fun setActivePresetId(presetId: String) {
        dataStore.edit { it[Keys.ACTIVE_PRESET_ID] = presetId }
    }

    suspend fun setFpsMode(mode: FpsMode) {
        dataStore.edit { it[Keys.FPS_MODE] = mode.name }
    }

    suspend fun setWeatherLocation(city: String, lat: Double, lon: Double) {
        dataStore.edit {
            it[Keys.WEATHER_CITY] = city
            it[Keys.WEATHER_LAT] = lat
            it[Keys.WEATHER_LON] = lon
            it[Keys.WEATHER_CACHED_AT] = 0L
        }
    }

    suspend fun setWeatherFahrenheit(useFahrenheit: Boolean) {
        dataStore.edit { it[Keys.WEATHER_FAHRENHEIT] = useFahrenheit }
    }

    suspend fun cacheWeather(tempC: Double, weatherCode: Int, timestampMs: Long) {
        dataStore.edit {
            it[Keys.WEATHER_TEMP_C] = tempC
            it[Keys.WEATHER_CODE] = weatherCode.toLong()
            it[Keys.WEATHER_CACHED_AT] = timestampMs
        }
    }

    suspend fun setFollowSystemTheme(follow: Boolean) {
        dataStore.edit { it[Keys.FOLLOW_SYSTEM_THEME] = follow }
    }
}
