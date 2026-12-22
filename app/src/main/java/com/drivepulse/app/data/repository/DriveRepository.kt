package com.drivepulse.app.data.repository

import com.drivepulse.app.data.local.DriveDao
import com.drivepulse.app.data.local.DriveEvent
import com.drivepulse.app.data.local.DriveSession
import com.drivepulse.app.data.local.Journey
import kotlinx.coroutines.flow.Flow

class DriveRepository(private val driveDao: DriveDao) {

    fun observeAllTrips(): Flow<List<DriveSession>> = driveDao.getAllTrips()

    fun observeAllJourneys(): Flow<List<Journey>> = driveDao.observeAllJourneys()

    fun observeEventsForSession(sessionId: Long): Flow<List<DriveEvent>> =
        driveDao.observeEventsForSession(sessionId)

    suspend fun saveTripWithEvents(
        session: DriveSession,
        events: List<DriveEvent>
    ): Long {
        val sessionId = driveDao.insertTrip(session)
        if (events.isNotEmpty()) {
            driveDao.insertEvents(events.map { it.copy(sessionId = sessionId) })
        }
        return sessionId
    }

    suspend fun importTrips(sessions: List<DriveSession>) {
        if (sessions.isNotEmpty()) {
            driveDao.insertAll(sessions)
        }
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

    suspend fun ungroupAndDeleteJourney(journeyId: Long) {
        driveDao.clearJourneyFromTrips(journeyId)
        driveDao.deleteJourneyById(journeyId)
    }
}
