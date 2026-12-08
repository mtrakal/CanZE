package lu.fisch.canze.ui.driving

import lu.fisch.canze.data.settings.inMemorySettings
import lu.fisch.canze.domain.driving.TripStart
import lu.fisch.canze.domain.settings.SettingsRepository

/** Settings in memory with the values of the driving screen set. */
class FakeSettingsRepository(destinationOdometer: Float = 0f, tripStart: TripStart = TripStart(0f, 0f, 0f)) : SettingsRepository by inMemorySettings() {
    override var destinationOdometer: Float = destinationOdometer

    override var tripStart: TripStart = tripStart
}
