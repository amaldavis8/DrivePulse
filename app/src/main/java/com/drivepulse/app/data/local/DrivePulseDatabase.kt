package com.drivepulse.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.drivepulse.app.domain.SafetyScoreCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

@Database(
    entities = [DriveSession::class, Journey::class, DriveEvent::class, SavedPlace::class],
    version = 6,
    exportSchema = false
)
abstract class DrivePulseDatabase : RoomDatabase() {

    abstract fun driveDao(): DriveDao

    companion object {
        @Volatile
        private var INSTANCE: DrivePulseDatabase? = null

        private val databaseScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE drive_sessions ADD COLUMN tripName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE drive_sessions ADD COLUMN movingSeconds INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE drive_sessions ADD COLUMN stoppedSeconds INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE drive_sessions ADD COLUMN journeyId INTEGER")
                db.execSQL("ALTER TABLE drive_sessions ADD COLUMN startLat REAL")
                db.execSQL("ALTER TABLE drive_sessions ADD COLUMN startLng REAL")
                db.execSQL("ALTER TABLE drive_sessions ADD COLUMN endLat REAL")
                db.execSQL("ALTER TABLE drive_sessions ADD COLUMN endLng REAL")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS journeys (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS drive_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sessionId INTEGER NOT NULL,
                        timestampMillis INTEGER NOT NULL,
                        eventType TEXT NOT NULL,
                        speedBeforeKmh REAL NOT NULL,
                        speedAfterKmh REAL NOT NULL,
                        deltaMps2 REAL NOT NULL,
                        latitude REAL,
                        longitude REAL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_drive_events_sessionId ON drive_events(sessionId)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE drive_sessions ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE drive_sessions ADD COLUMN stopCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE drive_sessions ADD COLUMN longestStopSeconds INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS saved_places (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        radiusMeters REAL NOT NULL DEFAULT 300.0
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): DrivePulseDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    DrivePulseDatabase::class.java,
                    "drivepulse_db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6
                    )
                    .addCallback(SeedCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class SeedCallback : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                databaseScope.launch {
                    INSTANCE?.driveDao()?.let { dao ->
                        if (dao.getTripCount() == 0) {
                            dao.insertAll(buildSeedTrips())
                        }
                    }
                }
            }
        }

        fun buildSeedTrips(nowMillis: Long = System.currentTimeMillis()): List<DriveSession> {
            val hour = TimeUnit.HOURS.toMillis(1)
            val minute = TimeUnit.MINUTES.toMillis(1)

            val trip1End = nowMillis - (3 * hour)
            val trip1Duration = 22
            val trip1Distance = 16.8f
            val trip1Score = SafetyScoreCalculator.calculate(trip1Distance, 0, 1, 0)

            val trip2End = nowMillis - (26 * hour)
            val trip2Duration = 38
            val trip2Distance = 41.2f
            val trip2Score = SafetyScoreCalculator.calculate(trip2Distance, 1, 1, 0)

            val trip3End = nowMillis - (54 * hour)
            val trip3Duration = 17
            val trip3Distance = 11.4f
            val trip3Score = SafetyScoreCalculator.calculate(trip3Distance, 2, 1, 1)

            return listOf(
                DriveSession(
                    startTimeMillis = trip1End - (trip1Duration * minute),
                    endTimeMillis = trip1End,
                    durationMinutes = trip1Duration,
                    distanceKm = trip1Distance,
                    topSpeedKmh = 78.4f,
                    avgSpeedKmh = 45.8f,
                    harshBrakeCount = 0,
                    rapidAccelerationCount = 1,
                    screenDistractionCount = 0,
                    safetyScore = trip1Score,
                    tripName = "Morning Commute (Sample)",
                    movingSeconds = 18 * 60,
                    stoppedSeconds = 4 * 60
                ),
                DriveSession(
                    startTimeMillis = trip2End - (trip2Duration * minute),
                    endTimeMillis = trip2End,
                    durationMinutes = trip2Duration,
                    distanceKm = trip2Distance,
                    topSpeedKmh = 104.2f,
                    avgSpeedKmh = 65.1f,
                    harshBrakeCount = 1,
                    rapidAccelerationCount = 1,
                    screenDistractionCount = 0,
                    safetyScore = trip2Score,
                    tripName = "Highway Run (Sample)",
                    movingSeconds = 35 * 60,
                    stoppedSeconds = 3 * 60
                ),
                DriveSession(
                    startTimeMillis = trip3End - (trip3Duration * minute),
                    endTimeMillis = trip3End,
                    durationMinutes = trip3Duration,
                    distanceKm = trip3Distance,
                    topSpeedKmh = 64.0f,
                    avgSpeedKmh = 40.2f,
                    harshBrakeCount = 2,
                    rapidAccelerationCount = 1,
                    screenDistractionCount = 1,
                    safetyScore = trip3Score,
                    tripName = "Evening City Errand (Sample)",
                    movingSeconds = 12 * 60,
                    stoppedSeconds = 5 * 60
                )
            )
        }
    }
}
