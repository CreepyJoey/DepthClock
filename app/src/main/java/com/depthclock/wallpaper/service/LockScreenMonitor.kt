package com.depthclock.wallpaper.service

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat

/**
 * Monitors Android Keyguard (Lock Screen) lock/unlock transitions so the wallpaper engine
 * can cleanly fade or reposition the app clock to avoid colliding with Android's system clock.
 */
class LockScreenMonitor(
    private val context: Context,
    private val onLockStateChanged: (Boolean) -> Unit
) {
    private val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_USER_PRESENT -> onLockStateChanged(false)
                Intent.ACTION_SCREEN_OFF,
                Intent.ACTION_SCREEN_ON -> onLockStateChanged(isLocked())
            }
        }
    }

    fun isLocked(): Boolean = keyguardManager?.isKeyguardLocked == true

    fun start() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            registered = true
        }
        onLockStateChanged(isLocked())
    }

    fun stop() {
        if (!registered) return
        runCatching { context.unregisterReceiver(receiver) }
        registered = false
    }
}
