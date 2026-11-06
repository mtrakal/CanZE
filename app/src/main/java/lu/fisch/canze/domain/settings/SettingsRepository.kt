package lu.fisch.canze.domain.settings

/** Access to the stored settings. */
interface SettingsRepository {

    /** Moves settings stored under the keys of old app versions to the current keys (once). */
    fun migrateOldSettings()

    /** The app version the settings were last used with; "" when unknown. */
    var appVersion: String

    fun load(): AppSettings
}
