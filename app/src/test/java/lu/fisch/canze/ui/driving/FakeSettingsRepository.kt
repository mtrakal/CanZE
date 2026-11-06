package lu.fisch.canze.ui.driving

import lu.fisch.canze.domain.driving.TripStart
import lu.fisch.canze.domain.settings.AppSettings
import lu.fisch.canze.domain.settings.SettingsRepository

/** Only the values of the driving screen. */
class FakeSettingsRepository(
    override var destinationOdometer: Float = 0f,
    override var tripStart: TripStart = TripStart(0f, 0f, 0f),
) : SettingsRepository {
    override fun migrateOldSettings() = Unit

    override var appVersion: String = ""

    override fun load(): AppSettings = error("not used")
}
