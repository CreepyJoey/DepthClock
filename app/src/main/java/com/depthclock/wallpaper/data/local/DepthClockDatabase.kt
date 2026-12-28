package com.depthclock.wallpaper.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [PresetEntity::class], version = 1, exportSchema = false)
abstract class DepthClockDatabase : RoomDatabase() {
    abstract fun presetDao(): PresetDao

    companion object {
        fun build(context: Context): DepthClockDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                DepthClockDatabase::class.java,
                "depth_clock.db"
            ).fallbackToDestructiveMigration().build()
    }
}
