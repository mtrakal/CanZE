package lu.fisch.canze.data.settings

import android.content.SharedPreferences
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.activities.SettingsActivity
import lu.fisch.canze.domain.settings.AppSettings
import lu.fisch.canze.domain.settings.SettingsRepository

/** [SettingsRepository] over the app's [SharedPreferences], with the keys of `SettingsActivity`. */
class SharedPreferencesSettingsRepository(private val prefs: SharedPreferences) : SettingsRepository {

    override fun migrateOldSettings() = SettingsActivity.convertOldSettings(prefs)

    override var appVersion: String
        get() = prefs.getString(SettingsActivity.SETTING_APP_VERSION, "").orEmpty()
        set(value) {
            prefs.edit().putString(SettingsActivity.SETTING_APP_VERSION, value).apply()
        }

    override fun load(): AppSettings = AppSettings(
        deviceName = prefs.getString(SettingsActivity.SETTING_DEVICE_NAME, null),
        deviceAddress = prefs.getString(SettingsActivity.SETTING_DEVICE_ADDRESS, null),
        httpGatewayUrl = prefs.getString(SettingsActivity.SETTING_DEVICE_HTTP_GATEWAY, null),
        deviceType = prefs.getString(SettingsActivity.SETTING_DEVICE_TYPE, "Arduino").orEmpty(),
        safeDrivingMode = prefs.getBoolean(SettingsActivity.SETTING_SECURITY_SAFE_MODE, true),
        backgroundMode = prefs.getBoolean(SettingsActivity.SETTING_DEVICE_USE_BACKGROUND_MODE, false),
        milesMode = prefs.getBoolean(SettingsActivity.SETTING_CAR_USE_MILES, false),
        altFieldsMode = prefs.getBoolean(SettingsActivity.SETTING_DEVICE_USE_ISOTP_FIELDS, false),
        debugLog = prefs.getBoolean(SettingsActivity.SETTING_LOGGING_DEBUG_LOG, false),
        fieldLog = prefs.getBoolean(SettingsActivity.SETTING_LOGGING_FIELDS_LOG, false),
        toastLevel = prefs.getInt(SettingsActivity.SETTING_DISPLAY_TOAST_LEVEL, MainActivity.TOAST_ELM.toInt()),
        car = prefs.getInt(SettingsActivity.SETTING_CAR_MODEL, MainActivity.CAR_NONE.toInt()),
    )
}
