package com.drivepulse.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "drive_sessions")
data class DriveSession(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val durationMinutes: Int,
    val distanceKm: Float,
    val topSpeedKmh: Float,
    val avgSpeedKmh: Float,
    val harshBrakeCount: Int,
    val rapidAccelerationCount: Int,
    val screenDistractionCount: Int,
    val safetyScore: Int,
    val tripName: String = "",
    val movingSeconds: Int = 0,
    val stoppedSeconds: Int = 0,
    val journeyId: Long? = null,
    val startLat: Double? = null,
    val startLng: Double? = null,
    val endLat: Double? = null,
    val endLng: Double? = null,
    val note: String = "",
    val stopCount: Int = 0,
    val longestStopSeconds: Int = 0
)
