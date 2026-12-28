package com.depthclock.wallpaper.engine.clock

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.depthclock.wallpaper.data.weather.WeatherSnapshot
import com.depthclock.wallpaper.domain.model.ComplicationsConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ComplicationsSnapshot(
    val dateText: String = "",
    val batteryText: String = "",
    val alarmText: String = "",
    val weatherText: String = ""
) {
    fun joinedLine(config: ComplicationsConfig): String {
        val parts = mutableListOf<String>()
        if (config.showDate && dateText.isNotBlank()) parts += dateText
        if (config.showWeather && weatherText.isNotBlank()) parts += weatherText
        if (config.showBattery && batteryText.isNotBlank()) parts += batteryText
        if (config.showNextAlarm && alarmText.isNotBlank()) parts += alarmText
        return parts.joinToString("  •  ")
    }
}

class DeviceComplicationsProvider(private val context: Context) {

    @Volatile
    private var latestWeather: WeatherSnapshot? = null

    @Volatile
    private var useFahrenheit: Boolean = false

    fun updateWeather(snapshot: WeatherSnapshot?, fahrenheit: Boolean) {
        latestWeather = snapshot
        useFahrenheit = fahrenheit
    }

    fun readSnapshot(config: ComplicationsConfig, nowMs: Long = System.currentTimeMillis()): ComplicationsSnapshot {
        val dateText = if (config.showDate) {
            runCatching {
                SimpleDateFormat(config.dateFormat.pattern, Locale.getDefault()).format(Date(nowMs))
            }.getOrDefault("")
        } else ""

        val batteryText = if (config.showBattery) readBatteryText() else ""
        val alarmText = if (config.showNextAlarm) readNextAlarmText() else ""
        val weatherText = if (config.showWeather) {
            latestWeather?.compactDisplay(useFahrenheit).orEmpty()
        } else ""

        return ComplicationsSnapshot(
            dateText = dateText,
            batteryText = batteryText,
            alarmText = alarmText,
            weatherText = weatherText
        )
    }

    private fun readBatteryText(): String {
        val intent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return ""

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        if (level < 0) return ""
        val pct = (level * 100) / scale
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return if (charging) "⚡$pct%" else "$pct%"
    }

    private fun readNextAlarmText(): String {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return ""
        val next = runCatching { am.nextAlarmClock }.getOrNull() ?: return ""
        val formatted = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(next.triggerTime))
        return "⏰ $formatted"
    }
}
