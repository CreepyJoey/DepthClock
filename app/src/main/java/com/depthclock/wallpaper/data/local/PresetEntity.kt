package com.depthclock.wallpaper.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "presets")
data class PresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isBuiltIn: Boolean,
    val configJson: String,
    val updatedAtEpochMs: Long
)
