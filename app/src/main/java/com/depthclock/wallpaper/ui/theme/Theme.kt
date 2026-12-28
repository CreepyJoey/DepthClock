package com.depthclock.wallpaper.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val ObsidianBg = Color(0xFF0B0D14)
val ObsidianSurface = Color(0xFF131724)
val GlassCardBg = Color(0xB8141928)
val GlassBorder = Color(0x2EFFFFFF)
val AccentCyan = Color(0xFF38BDF8)
val AccentViolet = Color(0xFFA78BFA)
val AccentEmerald = Color(0xFF34D399)
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)

private val DepthClockDarkScheme = darkColorScheme(
    primary = AccentCyan,
    onPrimary = Color(0xFF031522),
    primaryContainer = Color(0xFF0C2D48),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = AccentViolet,
    onSecondary = Color(0xFF1E1038),
    tertiary = AccentEmerald,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF1E2436),
    onSurfaceVariant = TextSecondary,
    outline = Color(0xFF334155)
)

private val DepthClockLightScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    secondary = Color(0xFF7C3AED),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569)
)

@Composable
fun DepthClockTheme(
    followSystemTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val darkTheme = if (followSystemTheme) isSystemInDarkTheme() else true
    val scheme = when {
        followSystemTheme && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DepthClockDarkScheme
        else -> DepthClockLightScheme
    }

    MaterialTheme(
        colorScheme = scheme,
        content = content
    )
}
