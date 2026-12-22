package com.drivepulse.app.domain

enum class MotionEventType {
    NONE,
    HARSH_BRAKE,
    RAPID_ACCELERATION
}

/**
 * Pure GPS-speedometer braking & acceleration detector.
 *
 * Completely immune to picking up, setting down, or bumping the phone.
 * Evaluates speed delta (m/s^2) between consecutive GPS fixes only when:
 *  - Vehicle is genuinely moving (>= 12 km/h on either previous or current fix)
 *  - GPS accuracy is reliable (<= 25 m)
 *  - Time delta between fixes is within a valid 0.5s..5.0s window
 */
object MotionClassifier {

    const val HARSH_BRAKE_THRESHOLD_MPS2 = -3.2f
    const val RAPID_ACCEL_THRESHOLD_MPS2 = 2.8f
    const val MIN_SPEED_KMH = 12.0f
    const val MAX_GPS_ACCURACY_METERS = 25.0f

    fun classifyGpsDelta(
        previousSpeedMps: Float,
        currentSpeedMps: Float,
        deltaTimeSeconds: Float,
        accuracyMeters: Float
    ): MotionEventType {
        if (deltaTimeSeconds < 0.5f || deltaTimeSeconds > 5.0f) return MotionEventType.NONE
        if (accuracyMeters > MAX_GPS_ACCURACY_METERS) return MotionEventType.NONE

        val prevKmh = previousSpeedMps * 3.6f
        val currKmh = currentSpeedMps * 3.6f
        if (prevKmh < MIN_SPEED_KMH && currKmh < MIN_SPEED_KMH) return MotionEventType.NONE

        val accelMps2 = (currentSpeedMps - previousSpeedMps) / deltaTimeSeconds
        return when {
            accelMps2 <= HARSH_BRAKE_THRESHOLD_MPS2 -> MotionEventType.HARSH_BRAKE
            accelMps2 >= RAPID_ACCEL_THRESHOLD_MPS2 -> MotionEventType.RAPID_ACCELERATION
            else -> MotionEventType.NONE
        }
    }
}
