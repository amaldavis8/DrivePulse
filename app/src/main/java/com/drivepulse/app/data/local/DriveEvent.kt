package com.drivepulse.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "drive_events",
    indices = [Index(value = ["sessionId"])]
)
data class DriveEvent(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val sessionId: Long,
    val timestampMillis: Long,
    val eventType: String, // HARSH_BRAKE, RAPID_ACCEL, SCREEN_UNLOCK
    val speedBeforeKmh: Float,
    val speedAfterKmh: Float,
    val deltaMps2: Float = 0f,
    val latitude: Double? = null,
    val longitude: Double? = null
)
