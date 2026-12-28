package com.depthclock.wallpaper

import com.depthclock.wallpaper.data.bundle.PresetBundleManager
import com.depthclock.wallpaper.domain.model.ClockType
import com.depthclock.wallpaper.domain.model.StarterPresets
import com.depthclock.wallpaper.domain.model.WallpaperConfig
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperConfigSerializationTest {

    @Test
    fun allStarterPresetsRoundTripThroughJson() {
        val json = PresetBundleManager.DefaultJson
        val starters = StarterPresets.all()
        assertEquals(6, starters.size)

        for (preset in starters) {
            val encoded = json.encodeToString(preset)
            val decoded = json.decodeFromString<WallpaperConfig>(encoded)
            assertEquals(preset, decoded)
        }
    }

    @Test
    fun starterPresetsIncludeBothDigitalAndAnalogClocks() {
        val types = StarterPresets.all().map { it.clock.type }.toSet()
        assertTrue(ClockType.DIGITAL in types)
        assertTrue(ClockType.ANALOG in types)
    }
}
