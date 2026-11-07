package lu.fisch.canze.domain.settings

import lu.fisch.canze.domain.driving.TripStart

/** Access to the stored settings. */
interface SettingsRepository {

    /** Moves settings stored under the keys of old app versions to the current keys (once). */
    fun migrateOldSettings()

    /** The app version the settings were last used with; "" when unknown. */
    var appVersion: String

    fun load(): AppSettings

    /** Driving screen: the odometer at the destination; 0 when none was set. */
    var destinationOdometer: Float

    /** Driving screen: where the trip consumption starts. */
    var tripStart: TripStart
}
