package com.drivepulse.app

import android.app.Application
import com.drivepulse.app.data.local.DrivePreferences
import com.drivepulse.app.data.local.DrivePulseDatabase
import com.drivepulse.app.data.repository.DriveRepository

class DrivePulseApp : Application() {
    val database: DrivePulseDatabase by lazy {
        DrivePulseDatabase.getInstance(this)
    }

    val repository: DriveRepository by lazy {
        DriveRepository(database.driveDao())
    }

    val preferences: DrivePreferences by lazy {
        DrivePreferences(this)
    }
}
