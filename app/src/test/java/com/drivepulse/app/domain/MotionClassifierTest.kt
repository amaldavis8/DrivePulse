package com.drivepulse.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MotionClassifierTest {

    @Test
    fun detectsHarshBrakeFromGpsSpeedDrop() {
        // 54 km/h (15 m/s) -> 39.6 km/h (11 m/s) in 1.0s = -4.0 m/s^2
        val result = MotionClassifier.classifyGpsDelta(
            previousSpeedMps = 15.0f,
            currentSpeedMps = 11.0f,
            deltaTimeSeconds = 1.0f,
            accuracyMeters = 8.0f
        )
        assertEquals(MotionEventType.HARSH_BRAKE, result)
    }

    @Test
    fun detectsRapidAccelerationFromGpsSpeedGain() {
        // 18 km/h (5 m/s) -> 30.6 km/h (8.5 m/s) in 1.0s = +3.5 m/s^2
        val result = MotionClassifier.classifyGpsDelta(
            previousSpeedMps = 5.0f,
            currentSpeedMps = 8.5f,
            deltaTimeSeconds = 1.0f,
            accuracyMeters = 6.0f
        )
        assertEquals(MotionEventType.RAPID_ACCELERATION, result)
    }

    @Test
    fun ignoresParkedOrLowSpeedNoise() {
        val result = MotionClassifier.classifyGpsDelta(
            previousSpeedMps = 2.0f,
            currentSpeedMps = 0.0f,
            deltaTimeSeconds = 0.5f,
            accuracyMeters = 5.0f
        )
        assertEquals(MotionEventType.NONE, result)
    }

    @Test
    fun ignoresPoorGpsAccuracySpikes() {
        val result = MotionClassifier.classifyGpsDelta(
            previousSpeedMps = 15.0f,
            currentSpeedMps = 8.0f,
            deltaTimeSeconds = 1.0f,
            accuracyMeters = 45.0f
        )
        assertEquals(MotionEventType.NONE, result)
    }
}
