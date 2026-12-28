package com.depthclock.wallpaper.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.depthclock.wallpaper.domain.model.AnalogStyle
import com.depthclock.wallpaper.domain.model.ClockBlendMode
import com.depthclock.wallpaper.domain.model.ClockFillMode
import com.depthclock.wallpaper.domain.model.ClockType
import com.depthclock.wallpaper.domain.model.ClockZLayer
import com.depthclock.wallpaper.domain.model.ComplicationsPlacement
import com.depthclock.wallpaper.domain.model.DateFormatStyle
import com.depthclock.wallpaper.domain.model.DigitalLayout
import com.depthclock.wallpaper.domain.model.FontPreset
import com.depthclock.wallpaper.domain.model.LockScreenBehavior
import com.depthclock.wallpaper.domain.model.ParticleStyle
import com.depthclock.wallpaper.domain.model.SceneSourceType
import com.depthclock.wallpaper.domain.model.ShaderPreset
import com.depthclock.wallpaper.domain.model.WallpaperConfig
import com.depthclock.wallpaper.ui.theme.AccentCyan
import com.depthclock.wallpaper.ui.theme.ColorSwatchPicker
import com.depthclock.wallpaper.ui.theme.GlassChip
import com.depthclock.wallpaper.ui.theme.GlassSliderRow
import com.depthclock.wallpaper.ui.theme.GlassToggleRow
import com.depthclock.wallpaper.ui.theme.SectionTitle
import com.depthclock.wallpaper.ui.theme.TextPrimary

enum class EditorTab(val label: String) {
    SCENE("Scene"),
    DEPTH("Depth"),
    CLOCK("Clock"),
    STYLE("Style"),
    WIDGETS("Widgets"),
    MOTION("Motion"),
    FX("FX")
}

@Composable
fun SceneTabContent(
    config: WallpaperConfig,
    onUpdate: (Boolean, (WallpaperConfig) -> WallpaperConfig) -> Unit,
    onPickPhoto: () -> Unit,
    onExtractPalette: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle("Wallpaper Source")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassChip(
                label = "Procedural Shader",
                selected = config.scene.sourceType == SceneSourceType.PROCEDURAL_SHADER,
                onClick = { onUpdate(true) { it.copy(scene = it.scene.copy(sourceType = SceneSourceType.PROCEDURAL_SHADER)) } }
            )
            GlassChip(
                label = "User Photo 3D",
                selected = config.scene.sourceType == SceneSourceType.USER_PHOTO,
                onClick = {
                    if (config.scene.photoAssetName == null) onPickPhoto()
                    else onUpdate(true) { it.copy(scene = it.scene.copy(sourceType = SceneSourceType.USER_PHOTO)) }
                }
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onPickPhoto,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = Color(0xFF031522))
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Pick Photo", fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            if (config.scene.photoAssetName != null) {
                OutlinedButton(onClick = onExtractPalette, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Rounded.ColorLens, contentDescription = null, tint = AccentCyan)
                    Spacer(Modifier.width(6.dp))
                    Text("Match Palette", color = TextPrimary, maxLines = 1)
                }
            }
        }

        if (config.scene.sourceType == SceneSourceType.PROCEDURAL_SHADER) {
            SectionTitle("GPU Shader Scene")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShaderPreset.entries.forEach { preset ->
                    GlassChip(
                        label = preset.displayName,
                        selected = config.scene.shaderPreset == preset,
                        onClick = { onUpdate(true) { it.copy(scene = it.scene.copy(shaderPreset = preset)) } }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            ColorSwatchPicker("Primary Sky / Base", config.scene.primaryColor) { col ->
                onUpdate(true) { it.copy(scene = it.scene.copy(primaryColor = col)) }
            }
            ColorSwatchPicker("Secondary Midtone", config.scene.secondaryColor) { col ->
                onUpdate(true) { it.copy(scene = it.scene.copy(secondaryColor = col)) }
            }
            ColorSwatchPicker("Accent Glow", config.scene.accentColor) { col ->
                onUpdate(true) { it.copy(scene = it.scene.copy(accentColor = col)) }
            }
            GlassSliderRow(
                label = "Shader Animation Speed",
                value = config.scene.animationSpeed,
                valueRange = 0f..2f,
                onValueChange = { v -> onUpdate(false) { it.copy(scene = it.scene.copy(animationSpeed = v)) } },
                valueText = "${"%.1f".format(config.scene.animationSpeed)}x"
            )
        }

        GlassToggleRow(
            label = "Auto Day / Night Adaptive Tone",
            subtitle = "Subtly adapts wallpaper exposure across day and night hours",
            checked = config.scene.dayNightAdaptive,
            onCheckedChange = { v -> onUpdate(true) { it.copy(scene = it.scene.copy(dayNightAdaptive = v)) } }
        )
        GlassToggleRow(
            label = "Dynamic Material You Palette",
            subtitle = "Auto-tint clock & glow from imported photos",
            checked = config.scene.useDynamicPalette,
            onCheckedChange = { v -> onUpdate(true) { it.copy(scene = it.scene.copy(useDynamicPalette = v)) } }
        )
    }
}

@Composable
fun DepthTabContent(
    config: WallpaperConfig,
    onUpdate: (Boolean, (WallpaperConfig) -> WallpaperConfig) -> Unit,
    onOpenMaskBrush: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle("Clock Z-Depth Plane")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ClockZLayer.entries.forEach { layer ->
                GlassChip(
                    label = layer.displayName,
                    selected = config.depth.clockZLayer == layer,
                    onClick = { onUpdate(true) { it.copy(depth = it.depth.copy(clockZLayer = layer)) } }
                )
            }
        }

        GlassToggleRow(
            label = "Foreground Subject Cutout",
            subtitle = "Allows foreground subjects / ridges to overlap the clock",
            checked = config.depth.enableSubjectCutout,
            onCheckedChange = { v -> onUpdate(true) { it.copy(depth = it.depth.copy(enableSubjectCutout = v)) } }
        )

        if (config.scene.sourceType == SceneSourceType.USER_PHOTO) {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onOpenMaskBrush,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = Color(0xFF031522))
            ) {
                Icon(Icons.Rounded.Brush, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Refine Cutout with Brush", fontWeight = FontWeight.SemiBold)
            }
        }

        SectionTitle("3D Parallax Intensity")
        GlassSliderRow(
            label = "Overall Parallax Depth",
            value = config.depth.parallaxStrength,
            valueRange = 0f..1.2f,
            onValueChange = { v -> onUpdate(false) { it.copy(depth = it.depth.copy(parallaxStrength = v)) } }
        )
        GlassSliderRow(
            label = "Foreground Subject Shift",
            value = config.depth.subjectParallaxMultiplier,
            valueRange = 0.5f..2.5f,
            onValueChange = { v -> onUpdate(false) { it.copy(depth = it.depth.copy(subjectParallaxMultiplier = v)) } },
            valueText = "${"%.2f".format(config.depth.subjectParallaxMultiplier)}x"
        )
        GlassSliderRow(
            label = "Clock Plane Shift",
            value = config.depth.clockParallaxMultiplier,
            valueRange = 0f..2.0f,
            onValueChange = { v -> onUpdate(false) { it.copy(depth = it.depth.copy(clockParallaxMultiplier = v)) } },
            valueText = "${"%.2f".format(config.depth.clockParallaxMultiplier)}x"
        )

        if (config.scene.sourceType == SceneSourceType.USER_PHOTO) {
            GlassSliderRow(
                label = "3D Depth-Map Displacement",
                value = config.depth.displacementStrength,
                valueRange = 0f..1.2f,
                onValueChange = { v -> onUpdate(false) { it.copy(depth = it.depth.copy(displacementStrength = v)) } }
            )
            GlassSliderRow(
                label = "Cutout Edge Threshold",
                value = config.depth.maskThreshold,
                valueRange = 0.1f..0.9f,
                onValueChange = { v -> onUpdate(false) { it.copy(depth = it.depth.copy(maskThreshold = v)) } }
            )
            GlassSliderRow(
                label = "Cutout Edge Feathering",
                value = config.depth.maskFeather,
                valueRange = 0f..1f,
                onValueChange = { v -> onUpdate(false) { it.copy(depth = it.depth.copy(maskFeather = v)) } }
            )
        }
    }
}

@Composable
fun ClockTabContent(
    config: WallpaperConfig,
    simulateLockScreen: Boolean,
    onToggleSimulateLockScreen: () -> Unit,
    onUpdate: (Boolean, (WallpaperConfig) -> WallpaperConfig) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        GlassToggleRow(
            label = "Show Background Clock",
            checked = config.clock.enabled,
            onCheckedChange = { v -> onUpdate(true) { it.copy(clock = it.clock.copy(enabled = v)) } }
        )

        SectionTitle("Clock Type")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ClockType.entries.forEach { type ->
                GlassChip(
                    label = type.displayName,
                    selected = config.clock.type == type,
                    onClick = { onUpdate(true) { it.copy(clock = it.clock.copy(type = type)) } }
                )
            }
        }

        if (config.clock.type == ClockType.DIGITAL) {
            SectionTitle("Digital Layout")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DigitalLayout.entries.forEach { layout ->
                    GlassChip(
                        label = layout.displayName,
                        selected = config.clock.digitalLayout == layout,
                        onClick = { onUpdate(true) { it.copy(clock = it.clock.copy(digitalLayout = layout)) } }
                    )
                }
            }
            GlassToggleRow(
                label = "24-Hour Format",
                checked = config.clock.use24Hour,
                onCheckedChange = { v -> onUpdate(true) { it.copy(clock = it.clock.copy(use24Hour = v)) } }
            )
            GlassToggleRow(
                label = "Leading Zero (09:41)",
                checked = config.clock.showLeadingZero,
                onCheckedChange = { v -> onUpdate(true) { it.copy(clock = it.clock.copy(showLeadingZero = v)) } }
            )
        } else {
            SectionTitle("Analog Dial Style")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalogStyle.entries.forEach { style ->
                    GlassChip(
                        label = style.displayName,
                        selected = config.clock.analogStyle == style,
                        onClick = { onUpdate(true) { it.copy(clock = it.clock.copy(analogStyle = style)) } }
                    )
                }
            }
            GlassToggleRow(
                label = "Smooth Sweep Second Hand",
                checked = config.clock.smoothAnalogSweep,
                onCheckedChange = { v -> onUpdate(true) { it.copy(clock = it.clock.copy(smoothAnalogSweep = v)) } }
            )
        }

        GlassToggleRow(
            label = "Show Seconds",
            checked = config.clock.showSeconds,
            onCheckedChange = { v -> onUpdate(true) { it.copy(clock = it.clock.copy(showSeconds = v)) } }
        )

        SectionTitle("3D Position & Perspective (or drag/pinch canvas)")
        GlassSliderRow(
            label = "Scale",
            value = config.clock.scale,
            valueRange = 0.35f..2.2f,
            onValueChange = { v -> onUpdate(false) { it.copy(clock = it.clock.copy(scale = v)) } },
            valueText = "${"%.2f".format(config.clock.scale)}x"
        )
        GlassSliderRow(
            label = "Vertical Position",
            value = config.clock.posY,
            valueRange = 0.1f..0.9f,
            onValueChange = { v -> onUpdate(false) { it.copy(clock = it.clock.copy(posY = v)) } }
        )
        GlassSliderRow(
            label = "3D Perspective Tilt X",
            value = config.clock.tiltX,
            valueRange = -35f..35f,
            onValueChange = { v -> onUpdate(false) { it.copy(clock = it.clock.copy(tiltX = v)) } },
            valueText = "${config.clock.tiltX.toInt()}°"
        )
        GlassSliderRow(
            label = "3D Perspective Tilt Y",
            value = config.clock.tiltY,
            valueRange = -35f..35f,
            onValueChange = { v -> onUpdate(false) { it.copy(clock = it.clock.copy(tiltY = v)) } },
            valueText = "${config.clock.tiltY.toInt()}°"
        )
        GlassSliderRow(
            label = "2D Rotation",
            value = config.clock.rotationZ,
            valueRange = -45f..45f,
            onValueChange = { v -> onUpdate(false) { it.copy(clock = it.clock.copy(rotationZ = v)) } },
            valueText = "${config.clock.rotationZ.toInt()}°"
        )

        SectionTitle("Lock Screen Overlap Handling")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LockScreenBehavior.entries.forEach { beh ->
                GlassChip(
                    label = beh.displayName,
                    selected = config.lockScreen.behavior == beh,
                    onClick = { onUpdate(true) { it.copy(lockScreen = it.lockScreen.copy(behavior = beh)) } }
                )
            }
        }
        if (config.lockScreen.behavior == LockScreenBehavior.CUSTOM_POSITION) {
            GlassSliderRow(
                label = "Lock Screen Vertical Position",
                value = config.lockScreen.customPosY,
                valueRange = 0.12f..0.88f,
                onValueChange = { v -> onUpdate(false) { it.copy(lockScreen = it.lockScreen.copy(customPosY = v)) } }
            )
            GlassSliderRow(
                label = "Lock Screen Scale",
                value = config.lockScreen.customScale,
                valueRange = 0.35f..1.5f,
                onValueChange = { v -> onUpdate(false) { it.copy(lockScreen = it.lockScreen.copy(customScale = v)) } },
                valueText = "${"%.2f".format(config.lockScreen.customScale)}x"
            )
        }
        GlassToggleRow(
            label = "Preview Lock Screen State",
            subtitle = "Test how the clock fades or repositions when phone is locked",
            checked = simulateLockScreen,
            onCheckedChange = { onToggleSimulateLockScreen() }
        )
    }
}

@Composable
fun StyleTabContent(
    config: WallpaperConfig,
    onUpdate: (Boolean, (WallpaperConfig) -> WallpaperConfig) -> Unit,
    onImportCustomFont: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle("Typography & Custom Font")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FontPreset.entries.forEach { preset ->
                val label = if (preset == FontPreset.CUSTOM && !config.style.customFontLabel.isNullOrBlank()) {
                    config.style.customFontLabel
                } else preset.displayName
                GlassChip(
                    label = label,
                    selected = config.style.fontPreset == preset,
                    onClick = {
                        if (preset == FontPreset.CUSTOM && config.style.customFontAssetName == null) {
                            onImportCustomFont()
                        } else {
                            onUpdate(true) { it.copy(style = it.style.copy(fontPreset = preset)) }
                        }
                    }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onImportCustomFont, shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Rounded.FontDownload, contentDescription = null, tint = AccentCyan)
            Spacer(Modifier.width(8.dp))
            Text("Import Custom .TTF / .OTF Font", color = TextPrimary)
        }

        GlassSliderRow(
            label = "Font Weight",
            value = config.style.fontWeight.toFloat(),
            valueRange = 100f..900f,
            onValueChange = { v -> onUpdate(false) { it.copy(style = it.style.copy(fontWeight = (v / 100f).toInt() * 100)) } },
            valueText = "${config.style.fontWeight}"
        )
        GlassSliderRow(
            label = "Letter Spacing",
            value = config.style.letterSpacing,
            valueRange = -0.08f..0.28f,
            onValueChange = { v -> onUpdate(false) { it.copy(style = it.style.copy(letterSpacing = v)) } },
            valueText = "${"%.2f".format(config.style.letterSpacing)}"
        )

        SectionTitle("Fill & Material")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ClockFillMode.entries.forEach { fill ->
                GlassChip(
                    label = fill.displayName,
                    selected = config.style.fillMode == fill,
                    onClick = { onUpdate(true) { it.copy(style = it.style.copy(fillMode = fill)) } }
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        ColorSwatchPicker("Primary Clock Color", config.style.primaryColor) { col ->
            onUpdate(true) { it.copy(style = it.style.copy(primaryColor = col)) }
        }
        ColorSwatchPicker("Secondary / Gradient Color", config.style.secondaryColor) { col ->
            onUpdate(true) { it.copy(style = it.style.copy(secondaryColor = col)) }
        }
        ColorSwatchPicker("Glow Color", config.style.glowColor) { col ->
            onUpdate(true) { it.copy(style = it.style.copy(glowColor = col)) }
        }

        GlassSliderRow(
            label = "Opacity",
            value = config.style.opacity,
            valueRange = 0.15f..1f,
            onValueChange = { v -> onUpdate(false) { it.copy(style = it.style.copy(opacity = v)) } }
        )
        GlassSliderRow(
            label = "3D Extruded Shadow Depth",
            value = config.style.shadowDepth3d,
            valueRange = 0f..1f,
            onValueChange = { v -> onUpdate(false) { it.copy(style = it.style.copy(shadowDepth3d = v)) } }
        )
        GlassSliderRow(
            label = "Outer Neon Glow",
            value = config.style.glowIntensity,
            valueRange = 0f..1f,
            onValueChange = { v -> onUpdate(false) { it.copy(style = it.style.copy(glowIntensity = v)) } }
        )

        SectionTitle("GPU Blend Mode")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ClockBlendMode.entries.forEach { blend ->
                GlassChip(
                    label = blend.displayName,
                    selected = config.style.blendMode == blend,
                    onClick = { onUpdate(true) { it.copy(style = it.style.copy(blendMode = blend)) } }
                )
            }
        }
    }
}

@Composable
fun WidgetsTabContent(
    config: WallpaperConfig,
    onUpdate: (Boolean, (WallpaperConfig) -> WallpaperConfig) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle("Live Complications")
        GlassToggleRow(
            label = "Date",
            checked = config.complications.showDate,
            onCheckedChange = { v -> onUpdate(true) { it.copy(complications = it.complications.copy(showDate = v)) } }
        )
        if (config.complications.showDate) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DateFormatStyle.entries.forEach { fmt ->
                    GlassChip(
                        label = fmt.displayName,
                        selected = config.complications.dateFormat == fmt,
                        onClick = { onUpdate(true) { it.copy(complications = it.complications.copy(dateFormat = fmt)) } }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        GlassToggleRow(
            label = "Weather (Open-Meteo)",
            subtitle = "Configure city & °C/°F in Global Settings",
            checked = config.complications.showWeather,
            onCheckedChange = { v -> onUpdate(true) { it.copy(complications = it.complications.copy(showWeather = v)) } }
        )
        GlassToggleRow(
            label = "Battery Level & Charging",
            checked = config.complications.showBattery,
            onCheckedChange = { v -> onUpdate(true) { it.copy(complications = it.complications.copy(showBattery = v)) } }
        )
        GlassToggleRow(
            label = "Next Scheduled Alarm",
            checked = config.complications.showNextAlarm,
            onCheckedChange = { v -> onUpdate(true) { it.copy(complications = it.complications.copy(showNextAlarm = v)) } }
        )

        SectionTitle("Placement & Size")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ComplicationsPlacement.entries.forEach { place ->
                GlassChip(
                    label = place.displayName,
                    selected = config.complications.placement == place,
                    onClick = { onUpdate(true) { it.copy(complications = it.complications.copy(placement = place)) } }
                )
            }
        }
        GlassSliderRow(
            label = "Widget Text Scale",
            value = config.complications.scale,
            valueRange = 0.6f..1.5f,
            onValueChange = { v -> onUpdate(false) { it.copy(complications = it.complications.copy(scale = v)) } },
            valueText = "${"%.2f".format(config.complications.scale)}x"
        )
        GlassSliderRow(
            label = "Widget Opacity",
            value = config.complications.opacity,
            valueRange = 0.2f..1f,
            onValueChange = { v -> onUpdate(false) { it.copy(complications = it.complications.copy(opacity = v)) } }
        )
    }
}

@Composable
fun MotionTabContent(
    config: WallpaperConfig,
    onUpdate: (Boolean, (WallpaperConfig) -> WallpaperConfig) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle("3D Motion Triggers")
        GlassToggleRow(
            label = "Gyroscope / Device Tilt",
            subtitle = "Tilts perspective & shifts layers as you move your phone",
            checked = config.motion.enableGyroscope,
            onCheckedChange = { v -> onUpdate(true) { it.copy(motion = it.motion.copy(enableGyroscope = v)) } }
        )
        if (config.motion.enableGyroscope) {
            GlassSliderRow(
                label = "Gyro Sensitivity",
                value = config.motion.gyroSensitivity,
                valueRange = 0.2f..2.0f,
                onValueChange = { v -> onUpdate(false) { it.copy(motion = it.motion.copy(gyroSensitivity = v)) } },
                valueText = "${"%.1f".format(config.motion.gyroSensitivity)}x"
            )
        }

        GlassToggleRow(
            label = "Home Screen Page Swipe",
            subtitle = "Shifts horizontal parallax as you swipe launcher pages",
            checked = config.motion.enableLauncherSwipe,
            onCheckedChange = { v -> onUpdate(true) { it.copy(motion = it.motion.copy(enableLauncherSwipe = v)) } }
        )
        if (config.motion.enableLauncherSwipe) {
            GlassSliderRow(
                label = "Swipe Parallax Sensitivity",
                value = config.motion.swipeSensitivity,
                valueRange = 0.2f..2.0f,
                onValueChange = { v -> onUpdate(false) { it.copy(motion = it.motion.copy(swipeSensitivity = v)) } },
                valueText = "${"%.1f".format(config.motion.swipeSensitivity)}x"
            )
        }

        GlassToggleRow(
            label = "Ambient Slow Drift / Breathing",
            subtitle = "Keeps subtle life in the scene even when phone is resting",
            checked = config.motion.enableAmbientDrift,
            onCheckedChange = { v -> onUpdate(true) { it.copy(motion = it.motion.copy(enableAmbientDrift = v)) } }
        )
        if (config.motion.enableAmbientDrift) {
            GlassSliderRow(
                label = "Ambient Drift Intensity",
                value = config.motion.ambientDriftAmount,
                valueRange = 0f..1f,
                onValueChange = { v -> onUpdate(false) { it.copy(motion = it.motion.copy(ambientDriftAmount = v)) } }
            )
        }

        GlassSliderRow(
            label = "Motion Smoothness (Damping)",
            value = config.motion.damping,
            valueRange = 0.04f..0.3f,
            onValueChange = { v -> onUpdate(false) { it.copy(motion = it.motion.copy(damping = v)) } },
            valueText = "${"%.2f".format(config.motion.damping)}"
        )
        GlassToggleRow(
            label = "Invert Parallax Axes",
            checked = config.motion.invertAxes,
            onCheckedChange = { v -> onUpdate(true) { it.copy(motion = it.motion.copy(invertAxes = v)) } }
        )
    }
}

@Composable
fun FxTabContent(
    config: WallpaperConfig,
    onUpdate: (Boolean, (WallpaperConfig) -> WallpaperConfig) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionTitle("Optics & Atmosphere")
        GlassSliderRow(
            label = "Background Depth-of-Field Blur",
            value = config.fx.backgroundBlur,
            valueRange = 0f..1f,
            onValueChange = { v -> onUpdate(false) { it.copy(fx = it.fx.copy(backgroundBlur = v)) } }
        )
        GlassSliderRow(
            label = "Edge Vignette",
            value = config.fx.vignetteIntensity,
            valueRange = 0f..1f,
            onValueChange = { v -> onUpdate(false) { it.copy(fx = it.fx.copy(vignetteIntensity = v)) } }
        )
        GlassSliderRow(
            label = "Background Dimming (Readability)",
            value = config.fx.dimming,
            valueRange = 0f..0.6f,
            onValueChange = { v -> onUpdate(false) { it.copy(fx = it.fx.copy(dimming = v)) } }
        )

        SectionTitle("Layered Depth Particles")
        GlassToggleRow(
            label = "Enable Floating Particles",
            checked = config.fx.enableParticles,
            onCheckedChange = { v -> onUpdate(true) { it.copy(fx = it.fx.copy(enableParticles = v)) } }
        )
        if (config.fx.enableParticles) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ParticleStyle.entries.forEach { style ->
                    GlassChip(
                        label = style.displayName,
                        selected = config.fx.particleStyle == style,
                        onClick = { onUpdate(true) { it.copy(fx = it.fx.copy(particleStyle = style)) } }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            GlassSliderRow(
                label = "Particle Density",
                value = config.fx.particleDensity,
                valueRange = 0.1f..1f,
                onValueChange = { v -> onUpdate(false) { it.copy(fx = it.fx.copy(particleDensity = v)) } }
            )
            GlassToggleRow(
                label = "Place Particles Behind Foreground Subject",
                checked = config.fx.particleBehindSubject,
                onCheckedChange = { v -> onUpdate(true) { it.copy(fx = it.fx.copy(particleBehindSubject = v)) } }
            )
        }
    }
}
