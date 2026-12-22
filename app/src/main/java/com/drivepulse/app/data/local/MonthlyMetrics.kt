package com.drivepulse.app.data.local

data class MonthlyMetrics(
    val tripCount: Int = 0,
    val totalDistanceKm: Float = 0f,
    val totalDurationMinutes: Int = 0,
    val avgSafetyScore: Float = 0f,
    val avgSpeedKmh: Float = 0f,
    val totalHarshBrakes: Int = 0,
    val totalRapidAccelerations: Int = 0,
    val totalScreenDistractions: Int = 0
)
