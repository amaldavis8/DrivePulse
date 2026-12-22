package com.drivepulse.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SafetyScoreCalculatorTest {

    @Test
    fun perfectTripScores100() {
        val score = SafetyScoreCalculator.calculate(
            distanceKm = 15.0f,
            harshBrakeCount = 0,
            rapidAccelerationCount = 0,
            screenDistractionCount = 0
        )
        assertEquals(100, score)
        assertEquals(SafetyRating.SMOOTH, SafetyScoreCalculator.ratingFor(score))
    }

    @Test
    fun deductionsPer10KmAndDistractionsAreExact() {
        // 10 km: 1 harsh brake (-5), 1 rapid accel (-3), 1 screen unlock (-2) = 90
        val score = SafetyScoreCalculator.calculate(
            distanceKm = 10.0f,
            harshBrakeCount = 1,
            rapidAccelerationCount = 1,
            screenDistractionCount = 1
        )
        assertEquals(90, score)
    }

    @Test
    fun scoreClampsBetweenZeroAndHundred() {
        val low = SafetyScoreCalculator.calculate(
            distanceKm = 2.0f,
            harshBrakeCount = 20,
            rapidAccelerationCount = 20,
            screenDistractionCount = 10
        )
        assertEquals(0, low)
        assertEquals(SafetyRating.AGGRESSIVE, SafetyScoreCalculator.ratingFor(low))
    }
}
