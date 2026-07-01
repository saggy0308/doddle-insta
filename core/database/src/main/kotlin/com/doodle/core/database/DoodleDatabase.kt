package com.doodle.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DoodleCacheEntry::class, HistoryEntry::class],
    version = 1,
    exportSchema = true,
)
abstract class DoodleDatabase : RoomDatabase() {
    abstract fun cacheDao(): DoodleCacheDao
    abstract fun historyDao(): HistoryDao

    companion object {
        private const val NAME = "doodle.db"

        fun build(context: Context): DoodleDatabase =
            Room.databaseBuilder(context.applicationContext, DoodleDatabase::class.java, NAME)
                // Cache/history are disposable; fall back to a rebuild rather than
                // shipping migrations for non-critical data.
                .fallbackToDestructiveMigration()
                .build()
    }
}
