package com.drivepulse.app

import android.app.Application
import com.drivepulse.app.data.local.DrivePreferences
import com.drivepulse.app.data.local.DrivePulseDatabase
import com.drivepulse.app.data.repository.DriveRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class DrivePulseApp : Application() {
    val appScope: CoroutineScope by lazy {
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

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
