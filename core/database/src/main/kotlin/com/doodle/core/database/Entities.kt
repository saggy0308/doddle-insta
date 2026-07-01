package com.doodle.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Cached AI output, keyed by a request signature (provider+model+prompt+aspect+
 * region+seed). [planJson] is the serialized DoodlePlan. Cheap way to avoid
 * repeat network calls for identical requests.
 */
@Entity(tableName = "doodle_cache")
data class DoodleCacheEntry(
    @PrimaryKey val signature: String,
    val planJson: String,
    val createdAt: Long,
)

/** A record of a generated (and optionally applied) doodle, for the history UI. */
@Entity(tableName = "doodle_history")
data class HistoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val prompt: String,
    val planJson: String,
    val createdAt: Long,
    val applied: Boolean,
)
