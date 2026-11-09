package lu.fisch.canze.data.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.settings.SettingKey
import lu.fisch.canze.domain.settings.SettingKeys

/**
 * Moves the settings of very old app versions ("deviceName", "car", "optDebugLog", …) to today's
 * keys, once (flag `appOldSettingsMigrated`). Was `SettingsActivity.convertOldSettings`; it runs
 * after the migration from SharedPreferences, before the first read of the DataStore.
 */
class OldSettingsMigration(private val logger: Logger) : DataMigration<Preferences> {

    override suspend fun shouldMigrate(currentData: Preferences): Boolean = !currentData.isTrue(SettingKeys.oldSettingsMigrated)

    override suspend fun migrate(currentData: Preferences): Preferences {
        val settings = currentData.toMutablePreferences()
        convertOldSettings(settings, logger)
        return settings.toPreferences()
    }

    override suspend fun cleanUp() = Unit

    companion object {
        private val OLD_THEME_KEY = SettingKey.Number(ThemeModeMigration.OLD_DISPLAY_THEME)

        /** `SettingsActivity.convertOldSettings` on [settings]: the values are read as text, as before. */
        fun convertOldSettings(settings: MutablePreferences, logger: Logger) {
            if (settings.isTrue(SettingKeys.oldSettingsMigrated)) return
            logger.d("Migrating old settings...")
            val oldSettings = settings.asMap().entries.associate { (key, value) -> key.name to value }
            logger.d("Settings before migration: $oldSettings")
            for ((name, value) in oldSettings) {
                if (convert(settings, name, value.toString())) settings.removeSetting(name)
            }
            settings.putSetting(SettingKeys.oldSettingsMigrated, true)
            logger.d("Settings after migration: " + settings.asMap().entries.associate { (key, value) -> key.name to value })
        }

        /** Stores the old setting [name] under its new key; false for a key that is not an old one. */
        @Suppress("CyclomaticComplexMethod") // one branch per old key, as the old `when`
        private fun convert(settings: MutablePreferences, name: String, oldValue: String): Boolean {
            when (name) {
                "deviceName" -> settings.putSetting(SettingKeys.deviceName, oldValue)
                "gatewayUrl" -> settings.putSetting(SettingKeys.httpGateway, oldValue)
                "startActivity" -> settings.putSetting(SettingKey.Number(ScreenKeysMigration.OLD_STARTUP_ACTIVITY), oldValue.toIntOrNull() ?: 0)
                "deviceAddress" -> settings.putSetting(SettingKeys.deviceAddress, oldValue)
                "device" -> settings.putSetting(SettingKeys.deviceType, oldValue)
                "car" -> settings.putSetting(SettingKeys.carModel, oldCar(oldValue))
                "optDebugLog" -> settings.putSetting(SettingKeys.debugLog, oldValue.toBoolean())
                "optToast" -> settings.putSetting(SettingKeys.toastLevel, oldValue.toIntOrNull() ?: MessageLevel.DEFAULT.value)
                "optBTBackground" -> settings.putSetting(SettingKeys.backgroundMode, oldValue.toBoolean())
                "optSafe" -> settings.putSetting(SettingKeys.safeDrivingMode, oldValue.toBoolean())
                "optMiles" -> settings.putSetting(SettingKeys.useMiles, oldValue.toBoolean())
                "optAltFields" -> settings.putSetting(SettingKeys.useIsotpFields, oldValue.toBoolean())
                "optFieldLog" -> settings.putSetting(SettingKeys.fieldLog, oldValue.toBoolean())
                "optDataExport" -> settings.putSetting(SettingKeys.useSdCard, oldValue.toBoolean())
                "optDark" -> settings.putSetting(OLD_THEME_KEY, oldValue.toIntOrNull() ?: AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
                "disclaimer" -> settings.putSetting(SettingKeys.disclaimerSeen, oldValue.toBoolean())
                "startMenu" -> settings.putSetting(SettingKey.Number(ScreenKeysMigration.OLD_STARTUP_MENU), oldValue.toIntOrNull() ?: 0)
                else -> return false
            }
            return true
        }

        private fun oldCar(value: String): Int = when (value) {
            "Zoé", "ZOE", "ZOE Q210" -> CarInfo.CAR_ZOE_Q210
            "ZOE R240" -> CarInfo.CAR_ZOE_R240
            "ZOE Q90" -> CarInfo.CAR_ZOE_Q90
            "ZOE R90", "ZOE R90/110" -> CarInfo.CAR_ZOE_R90
            "ZOE ZE50" -> CarInfo.CAR_X10PH2
            "DACIA SPRING" -> CarInfo.CAR_SPRING
            else -> CarInfo.CAR_NONE
        }.toInt()

        private fun Preferences.isTrue(key: SettingKey.Flag): Boolean = key.cast(setting(key.name)) == true
    }
}
