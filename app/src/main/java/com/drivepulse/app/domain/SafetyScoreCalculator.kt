package com.drivepulse.app.domain

import kotlin.math.roundToInt

enum class SafetyRating(val label: String) {
    SMOOTH("Smooth & Responsible"),
    MODERATE("Moderate"),
    AGGRESSIVE("Aggressive")
}

data class ScoreBreakdown(
    val baseScore: Int = 100,
    val harshBrakeDeduction: Float,
    val rapidAccelDeduction: Float,
    val distractionDeduction: Float,
    val finalScore: Int
)

object SafetyScoreCalculator {

    private const val BASE_SCORE = 100f
    private const val HARSH_BRAKE_PENALTY_PER_10KM = 5f
    private const val RAPID_ACCEL_PENALTY_PER_10KM = 3f
    private const val SCREEN_DISTRACTION_PENALTY = 2f
    private const val MIN_NORMALIZATION_DISTANCE_KM = 1.0f

    fun calculateBreakdown(
        distanceKm: Float,
        harshBrakeCount: Int,
        rapidAccelerationCount: Int,
        screenDistractionCount: Int
    ): ScoreBreakdown {
        val safeDistance = distanceKm.coerceAtLeast(MIN_NORMALIZATION_DISTANCE_KM)
        val perTenKmFactor = 10f / safeDistance

        val harshBrakeDeduction =
            harshBrakeCount.coerceAtLeast(0) * HARSH_BRAKE_PENALTY_PER_10KM * perTenKmFactor
        val rapidAccelDeduction =
            rapidAccelerationCount.coerceAtLeast(0) * RAPID_ACCEL_PENALTY_PER_10KM * perTenKmFactor
        val distractionDeduction =
            screenDistractionCount.coerceAtLeast(0) * SCREEN_DISTRACTION_PENALTY

        val rawScore = BASE_SCORE - harshBrakeDeduction - rapidAccelDeduction - distractionDeduction
        return ScoreBreakdown(
            baseScore = 100,
            harshBrakeDeduction = harshBrakeDeduction,
            rapidAccelDeduction = rapidAccelDeduction,
            distractionDeduction = distractionDeduction,
            finalScore = rawScore.roundToInt().coerceIn(0, 100)
        )
    }

    fun calculate(
        distanceKm: Float,
        harshBrakeCount: Int,
        rapidAccelerationCount: Int,
        screenDistractionCount: Int
    ): Int = calculateBreakdown(
        distanceKm = distanceKm,
        harshBrakeCount = harshBrakeCount,
        rapidAccelerationCount = rapidAccelerationCount,
        screenDistractionCount = screenDistractionCount
    ).finalScore

    fun ratingFor(score: Int): SafetyRating = when {
        score >= 80 -> SafetyRating.SMOOTH
        score >= 60 -> SafetyRating.MODERATE
        else -> SafetyRating.AGGRESSIVE
    }

    fun smoothnessRatio(eventCount: Int, totalDistanceKm: Float, weightPerEvent: Float): Float {
        if (totalDistanceKm <= 0f) return 1f
        val eventsPer10Km = eventCount * (10f / totalDistanceKm.coerceAtLeast(1f))
        return (1f - (eventsPer10Km * weightPerEvent)).coerceIn(0.08f, 1f)
    }
}
