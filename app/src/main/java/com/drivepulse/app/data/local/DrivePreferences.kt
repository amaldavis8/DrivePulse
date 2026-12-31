package com.drivepulse.app.data.local

import android.content.Context

data class PairedCarConfig(
    val deviceName: String? = null,
    val deviceAddress: String? = null,
    val requireAndroidAuto: Boolean = true,
    val activeJourneyId: Long? = null,
    val autoMergeShortStops: Boolean = true,
    val postDriveSummaryEnabled: Boolean = true
)

class DrivePreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun getPairedCarConfig(): PairedCarConfig {
        val rawJourneyId = prefs.getLong(KEY_ACTIVE_JOURNEY_ID, -1L)
        return PairedCarConfig(
            deviceName = prefs.getString(KEY_CAR_NAME, null),
            deviceAddress = prefs.getString(KEY_CAR_ADDRESS, null),
            requireAndroidAuto = prefs.getBoolean(KEY_REQUIRE_ANDROID_AUTO, true),
            activeJourneyId = if (rawJourneyId > 0L) rawJourneyId else null,
            autoMergeShortStops = prefs.getBoolean(KEY_AUTO_MERGE_SHORT_STOPS, true),
            postDriveSummaryEnabled = prefs.getBoolean(KEY_POST_DRIVE_SUMMARY, true)
        )
    }

    fun saveSelectedCar(name: String?, address: String?) {
        prefs.edit()
            .putString(KEY_CAR_NAME, name)
            .putString(KEY_CAR_ADDRESS, address)
            .apply()
    }

    fun setRequireAndroidAuto(required: Boolean) {
        prefs.edit()
            .putBoolean(KEY_REQUIRE_ANDROID_AUTO, required)
            .apply()
    }

    fun setAutoMergeShortStops(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_AUTO_MERGE_SHORT_STOPS, enabled)
            .apply()
    }

    fun isAutoMergeShortStopsEnabled(): Boolean =
        prefs.getBoolean(KEY_AUTO_MERGE_SHORT_STOPS, true)

    fun setPostDriveSummaryEnabled(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_POST_DRIVE_SUMMARY, enabled)
            .apply()
    }

    fun isPostDriveSummaryEnabled(): Boolean =
        prefs.getBoolean(KEY_POST_DRIVE_SUMMARY, true)

    fun setActiveJourneyId(journeyId: Long?) {
        prefs.edit()
            .putLong(KEY_ACTIVE_JOURNEY_ID, journeyId ?: -1L)
            .apply()
    }

    fun getActiveJourneyId(): Long? {
        val id = prefs.getLong(KEY_ACTIVE_JOURNEY_ID, -1L)
        return if (id > 0L) id else null
    }

    companion object {
        private const val PREFS_NAME = "drivepulse_prefs"
        private const val KEY_CAR_NAME = "selected_car_name"
        private const val KEY_CAR_ADDRESS = "selected_car_address"
        private const val KEY_REQUIRE_ANDROID_AUTO = "require_android_auto"
        private const val KEY_ACTIVE_JOURNEY_ID = "active_journey_id"
        private const val KEY_AUTO_MERGE_SHORT_STOPS = "auto_merge_short_stops"
        private const val KEY_POST_DRIVE_SUMMARY = "post_drive_summary_enabled"
    }
}
