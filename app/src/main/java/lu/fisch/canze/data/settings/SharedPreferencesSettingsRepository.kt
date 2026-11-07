package lu.fisch.canze.data.settings

import android.content.SharedPreferences
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.activities.SettingsActivity
import lu.fisch.canze.domain.driving.TripStart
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

    /** As `DrivingActivity.getDestOdo` / `saveDestOdo` (old versions stored an integer). */
    override var destinationOdometer: Float
        get() = try {
            prefs.getFloat(KEY_DEST_ODO, 0f)
        } catch (expected: ClassCastException) {
            prefs.getInt(KEY_DEST_ODO, 0).toFloat()
        }
        set(value) {
            prefs.edit().putFloat(KEY_DEST_ODO, value).apply()
        }

    /** As `DrivingActivity.getSavedTripStart`: a value of the wrong type keeps the defaults from there on. */
    override var tripStart: TripStart
        get() {
            var start = TripStart()
            try {
                start = start.copy(savedTripStart = prefs.getFloat(KEY_SAVED_TRIP_START, 0f))
                start = start.copy(startDistance = prefs.getFloat(KEY_START_DISTANCE, 0f))
                start = start.copy(startEnergy = prefs.getFloat(KEY_START_ENERGY, 0f))
            } catch (expected: ClassCastException) {
                // as before: too unimportant to try getInt
            }
            return start
        }
        set(value) {
            prefs.edit()
                .putFloat(KEY_SAVED_TRIP_START, value.savedTripStart)
                .putFloat(KEY_START_DISTANCE, value.startDistance)
                .putFloat(KEY_START_ENERGY, value.startEnergy)
                .apply()
        }

    private companion object {
        const val KEY_DEST_ODO = "destOdo"
        const val KEY_SAVED_TRIP_START = "savedTripStart"
        const val KEY_START_DISTANCE = "startBdistance"
        const val KEY_START_ENERGY = "startBenergy"
    }
}
