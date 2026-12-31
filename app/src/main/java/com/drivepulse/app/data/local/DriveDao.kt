package com.drivepulse.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface DriveDao {

    @Query("SELECT * FROM drive_sessions ORDER BY startTimeMillis DESC")
    fun getAllTrips(): Flow<List<DriveSession>>

    @Query("SELECT * FROM drive_sessions WHERE startTimeMillis >= :sinceMillis ORDER BY startTimeMillis DESC")
    fun getTripsSince(sinceMillis: Long): Flow<List<DriveSession>>

    @Query(
        """
        SELECT
            COUNT(*) AS tripCount,
            COALESCE(SUM(distanceKm), 0.0) AS totalDistanceKm,
            COALESCE(SUM(durationMinutes), 0) AS totalDurationMinutes,
            COALESCE(AVG(safetyScore), 0.0) AS avgSafetyScore,
            COALESCE(AVG(avgSpeedKmh), 0.0) AS avgSpeedKmh,
            COALESCE(SUM(harshBrakeCount), 0) AS totalHarshBrakes,
            COALESCE(SUM(rapidAccelerationCount), 0) AS totalRapidAccelerations,
            COALESCE(SUM(screenDistractionCount), 0) AS totalScreenDistractions
        FROM drive_sessions
        WHERE startTimeMillis >= :monthStartMillis
        """
    )
    fun getMonthlyMetrics(monthStartMillis: Long): Flow<MonthlyMetrics>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrip(session: DriveSession): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sessions: List<DriveSession>)

    @Delete
    suspend fun deleteTrip(session: DriveSession)

    @Query("DELETE FROM drive_sessions WHERE id = :tripId")
    suspend fun deleteTripById(tripId: Long)

    @Query("SELECT COUNT(*) FROM drive_sessions")
    suspend fun getTripCount(): Int

    // Driving Event Timeline
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<DriveEvent>)

    @Query("SELECT * FROM drive_events WHERE sessionId = :sessionId ORDER BY timestampMillis ASC")
    fun observeEventsForSession(sessionId: Long): Flow<List<DriveEvent>>

    @Query("DELETE FROM drive_events WHERE sessionId = :sessionId")
    suspend fun deleteEventsForSession(sessionId: Long)

    // Journeys (Clubbed multi-day trips)
    @Query("SELECT * FROM journeys ORDER BY createdAtMillis DESC")
    fun observeAllJourneys(): Flow<List<Journey>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJourney(journey: Journey): Long

    @Query("UPDATE drive_sessions SET journeyId = :journeyId WHERE id IN (:tripIds)")
    suspend fun assignTripsToJourney(tripIds: List<Long>, journeyId: Long?)

    @Query("UPDATE drive_sessions SET journeyId = NULL WHERE journeyId = :journeyId")
    suspend fun clearJourneyFromTrips(journeyId: Long)

    @Query("SELECT * FROM drive_sessions ORDER BY startTimeMillis DESC")
    suspend fun getAllTripsOnce(): List<DriveSession>

    @Query("SELECT * FROM drive_events ORDER BY timestampMillis ASC")
    suspend fun getAllEventsOnce(): List<DriveEvent>

    @Query("SELECT * FROM journeys ORDER BY createdAtMillis DESC")
    suspend fun getAllJourneysOnce(): List<Journey>

    @Query("UPDATE drive_sessions SET tripName = :tripName WHERE id = :tripId")
    suspend fun updateTripName(tripId: Long, tripName: String)

    @Query("UPDATE drive_sessions SET tripName = :tripName, note = :note WHERE id = :tripId")
    suspend fun updateTripNameAndNote(tripId: Long, tripName: String, note: String)

    @Transaction
    suspend fun insertTripWithEventsAtomic(
        session: DriveSession,
        events: List<DriveEvent>
    ): Long {
        val sessionId = insertTrip(session)
        if (events.isNotEmpty()) {
            insertEvents(events.map { it.copy(id = 0L, sessionId = sessionId) })
        }
        return sessionId
    }

    @Transaction
    suspend fun updateMergedTripWithNewEventsAtomic(
        mergedSession: DriveSession,
        newEvents: List<DriveEvent>
    ) {
        updateTrip(mergedSession)
        if (newEvents.isNotEmpty()) {
            insertEvents(newEvents.map { it.copy(id = 0L, sessionId = mergedSession.id) })
        }
    }

    @Query("SELECT * FROM drive_sessions ORDER BY endTimeMillis DESC LIMIT 1")
    suspend fun getLatestTripOnce(): DriveSession?

    @Query("SELECT * FROM drive_sessions WHERE id IN (:ids) ORDER BY startTimeMillis ASC")
    suspend fun getTripsByIdsOnce(ids: List<Long>): List<DriveSession>

    @androidx.room.Update
    suspend fun updateTrip(session: DriveSession)

    @Query("UPDATE drive_events SET sessionId = :targetSessionId WHERE sessionId IN (:fromSessionIds)")
    suspend fun reassignEventsToSession(fromSessionIds: List<Long>, targetSessionId: Long)

    @Query("DELETE FROM drive_sessions WHERE id IN (:ids)")
    suspend fun deleteTripsByIds(ids: List<Long>)

    @Query("DELETE FROM journeys WHERE id = :journeyId")
    suspend fun deleteJourneyById(journeyId: Long)

    // Saved Places (custom geofenced labels checked before Nominatim/Geocoder)
    @Query("SELECT * FROM saved_places ORDER BY name COLLATE NOCASE ASC")
    fun observeSavedPlaces(): Flow<List<SavedPlace>>

    @Query("SELECT * FROM saved_places ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllSavedPlaces(): List<SavedPlace>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedPlace(place: SavedPlace): Long

    @Delete
    suspend fun deleteSavedPlace(place: SavedPlace)
}
