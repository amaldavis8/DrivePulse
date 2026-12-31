package com.drivepulse.app.data.repository

import com.drivepulse.app.data.local.DriveDao
import com.drivepulse.app.data.local.DriveEvent
import com.drivepulse.app.data.local.DriveSession
import com.drivepulse.app.data.local.Journey
import com.drivepulse.app.data.local.SavedPlace
import com.drivepulse.app.domain.BackupSerializer
import com.drivepulse.app.domain.DrivePulseBackup
import com.drivepulse.app.domain.RestoreResult
import kotlinx.coroutines.flow.Flow

class DriveRepository(private val driveDao: DriveDao) {

    fun observeAllTrips(): Flow<List<DriveSession>> = driveDao.getAllTrips()

    fun observeAllJourneys(): Flow<List<Journey>> = driveDao.observeAllJourneys()

    fun observeSavedPlaces(): Flow<List<SavedPlace>> = driveDao.observeSavedPlaces()

    suspend fun getAllSavedPlaces(): List<SavedPlace> = driveDao.getAllSavedPlaces()

    suspend fun insertSavedPlace(place: SavedPlace): Long = driveDao.insertSavedPlace(place)

    suspend fun deleteSavedPlace(place: SavedPlace) = driveDao.deleteSavedPlace(place)

    fun observeEventsForSession(sessionId: Long): Flow<List<DriveEvent>> =
        driveDao.observeEventsForSession(sessionId)

    suspend fun saveTripWithEvents(
        session: DriveSession,
        events: List<DriveEvent>
    ): Long = driveDao.insertTripWithEventsAtomic(session, events)

    suspend fun importTrips(sessions: List<DriveSession>) {
        if (sessions.isNotEmpty()) {
            driveDao.insertAll(sessions)
        }
    }

    suspend fun updateTripName(tripId: Long, tripName: String) {
        driveDao.updateTripName(tripId, tripName.trim())
    }

    suspend fun updateTripNameAndNote(tripId: Long, tripName: String, note: String) {
        driveDao.updateTripNameAndNote(tripId, tripName.trim(), note.trim())
    }

    suspend fun buildFullBackup(): DrivePulseBackup {
        return DrivePulseBackup(
            schemaVersion = BackupSerializer.SCHEMA_VERSION,
            exportedAtMillis = System.currentTimeMillis(),
            journeys = driveDao.getAllJourneysOnce(),
            trips = driveDao.getAllTripsOnce(),
            events = driveDao.getAllEventsOnce(),
            savedPlaces = driveDao.getAllSavedPlaces()
        )
    }

    suspend fun restoreFullBackup(backup: DrivePulseBackup): RestoreResult {
        val existingJourneys = driveDao.getAllJourneysOnce()
        val existingTrips = driveDao.getAllTripsOnce()
        val existingSavedPlaces = driveDao.getAllSavedPlaces()
        val plan = BackupSerializer.planRestore(
            backup = backup,
            existingJourneys = existingJourneys,
            existingTrips = existingTrips,
            existingSavedPlaces = existingSavedPlaces
        )

        val journeyIdMap = plan.reusedJourneyIdMap.toMutableMap()
        var journeysAdded = 0
        for (journey in plan.newJourneys) {
            val newId = driveDao.insertJourney(journey.copy(id = 0L))
            journeyIdMap[journey.id] = newId
            journeysAdded++
        }

        var tripsAdded = 0
        var eventsAdded = 0
        for (trip in plan.newTrips) {
            val remappedJourneyId = trip.journeyId?.let { journeyIdMap[it] }
            val newSessionId = driveDao.insertTrip(
                trip.copy(
                    id = 0L,
                    journeyId = remappedJourneyId
                )
            )
            tripsAdded++

            val tripEvents = plan.eventsByBackupSessionId[trip.id].orEmpty()
            if (tripEvents.isNotEmpty()) {
                driveDao.insertEvents(
                    tripEvents.map { event ->
                        event.copy(id = 0L, sessionId = newSessionId)
                    }
                )
                eventsAdded += tripEvents.size
            }
        }

        var savedPlacesAdded = 0
        for (place in plan.newSavedPlaces) {
            driveDao.insertSavedPlace(place.copy(id = 0L))
            savedPlacesAdded++
        }

        return RestoreResult(
            tripsAdded = tripsAdded,
            tripsSkipped = plan.skippedTripCount,
            journeysAdded = journeysAdded,
            eventsAdded = eventsAdded,
            savedPlacesAdded = savedPlacesAdded
        )
    }

    suspend fun deleteTrip(session: DriveSession) {
        driveDao.deleteEventsForSession(session.id)
        driveDao.deleteTrip(session)
    }

    suspend fun createJourney(name: String, tripIds: List<Long> = emptyList()): Long {
        val journeyId = driveDao.insertJourney(Journey(name = name.trim()))
        if (tripIds.isNotEmpty()) {
            driveDao.assignTripsToJourney(tripIds, journeyId)
        }
        return journeyId
    }

    suspend fun getLatestTripOnce(): DriveSession? = driveDao.getLatestTripOnce()

    suspend fun saveMergedTripWithNewEvents(
        mergedSession: DriveSession,
        newEvents: List<DriveEvent>
    ) {
        driveDao.updateMergedTripWithNewEventsAtomic(mergedSession, newEvents)
    }

    suspend fun mergeTripsByIds(
        tripIds: List<Long>,
        resolvedNameProvider: suspend (DriveSession, DriveSession) -> String
    ): DriveSession? {
        if (tripIds.size < 2) return null
        val trips = driveDao.getTripsByIdsOnce(tripIds)
        if (trips.size < 2) return null

        val first = trips.first()
        val last = trips.last()
        val resolvedName = resolvedNameProvider(first, last)
        val merged = com.drivepulse.app.domain.TripMerger.mergeChronological(trips, resolvedName)

        driveDao.updateTrip(merged)
        val absorbedIds = trips.drop(1).map { it.id }
        driveDao.reassignEventsToSession(absorbedIds, merged.id)
        driveDao.deleteTripsByIds(absorbedIds)
        return merged
    }

    suspend fun ungroupAndDeleteJourney(journeyId: Long) {
        driveDao.clearJourneyFromTrips(journeyId)
        driveDao.deleteJourneyById(journeyId)
    }
}
