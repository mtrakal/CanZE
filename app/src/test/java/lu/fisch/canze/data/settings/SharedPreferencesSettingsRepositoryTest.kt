package lu.fisch.canze.data.settings

import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.activities.SettingsActivity
import lu.fisch.canze.domain.driving.TripStart
import lu.fisch.canze.domain.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedPreferencesSettingsRepositoryTest {

    @Test
    fun withNothingStored_theDefaultsOfLoadSettingsAreUsed() {
        val settings = SharedPreferencesSettingsRepository(InMemorySharedPreferences()).load()

        assertEquals(
            AppSettings(
                deviceName = null,
                deviceAddress = null,
                httpGatewayUrl = null,
                deviceType = "Arduino",
                safeDrivingMode = true,
                backgroundMode = false,
                milesMode = false,
                altFieldsMode = false,
                debugLog = false,
                fieldLog = false,
                toastLevel = MainActivity.TOAST_ELM.toInt(),
                car = MainActivity.CAR_NONE.toInt(),
            ),
            settings,
        )
    }

    @Test
    fun storedValuesAreReadUnderTheSettingsActivityKeys() {
        val prefs = InMemorySharedPreferences(
            mapOf(
                SettingsActivity.SETTING_DEVICE_NAME to "Vgate",
                SettingsActivity.SETTING_DEVICE_ADDRESS to "BLE:AA:BB:CC:DD:EE:FF",
                SettingsActivity.SETTING_DEVICE_HTTP_GATEWAY to "http://gw",
                SettingsActivity.SETTING_DEVICE_TYPE to "ELM327Ble",
                SettingsActivity.SETTING_SECURITY_SAFE_MODE to false,
                SettingsActivity.SETTING_DEVICE_USE_BACKGROUND_MODE to true,
                SettingsActivity.SETTING_CAR_USE_MILES to true,
                SettingsActivity.SETTING_DEVICE_USE_ISOTP_FIELDS to true,
                SettingsActivity.SETTING_LOGGING_DEBUG_LOG to true,
                SettingsActivity.SETTING_LOGGING_FIELDS_LOG to true,
                SettingsActivity.SETTING_DISPLAY_TOAST_LEVEL to MainActivity.TOAST_ELMCAR.toInt(),
                SettingsActivity.SETTING_CAR_MODEL to MainActivity.CAR_SPRING.toInt(),
            ),
        )

        val settings = SharedPreferencesSettingsRepository(prefs).load()

        assertEquals(
            AppSettings(
                deviceName = "Vgate",
                deviceAddress = "BLE:AA:BB:CC:DD:EE:FF",
                httpGatewayUrl = "http://gw",
                deviceType = "ELM327Ble",
                safeDrivingMode = false,
                backgroundMode = true,
                milesMode = true,
                altFieldsMode = true,
                debugLog = true,
                fieldLog = true,
                toastLevel = MainActivity.TOAST_ELMCAR.toInt(),
                car = MainActivity.CAR_SPRING.toInt(),
            ),
            settings,
        )
    }

    @Test
    fun aStoredNullDeviceTypeReadsAsEmpty() {
        val prefs = InMemorySharedPreferences(mapOf(SettingsActivity.SETTING_DEVICE_TYPE to null))

        assertEquals("", SharedPreferencesSettingsRepository(prefs).load().deviceType)
    }

    @Test
    fun appVersionIsStoredAndReadBack() {
        val prefs = InMemorySharedPreferences()
        val repository = SharedPreferencesSettingsRepository(prefs)

        assertEquals("", repository.appVersion)
        repository.appVersion = "1.68"

        assertEquals("1.68", repository.appVersion)
        assertEquals("1.68", prefs.getString(SettingsActivity.SETTING_APP_VERSION, null))
    }

    @Test
    fun migrateOldSettings_movesOldKeysOnce() {
        val prefs = InMemorySharedPreferences(mapOf("device" to "ELM327", "car" to "ZOE ZE50"))
        val repository = SharedPreferencesSettingsRepository(prefs)

        repository.migrateOldSettings()

        val settings = repository.load()
        assertEquals("ELM327", settings.deviceType)
        assertEquals(MainActivity.CAR_X10PH2.toInt(), settings.car)
        assertFalse(prefs.contains("device"))
        assertTrue(prefs.getBoolean(SettingsActivity.SETTING_APP_OLD_SETTINGS_MIGRATED, false))
    }

    @Test
    fun drivingValues_defaultsAndRoundTrip() {
        val repository = SharedPreferencesSettingsRepository(InMemorySharedPreferences())

        assertEquals(0f, repository.destinationOdometer)
        assertEquals(TripStart(0f, 0f, 0f), repository.tripStart)

        repository.destinationOdometer = 1234.5f
        repository.tripStart = TripStart(900f, 12f, 3f)

        assertEquals(1234.5f, repository.destinationOdometer)
        assertEquals(TripStart(900f, 12f, 3f), repository.tripStart)
    }

    @Test
    fun drivingValues_oldTypesAsDrivingActivity() {
        // an old version stored the destination as an integer
        val prefs = InMemorySharedPreferences(mapOf("destOdo" to 500, "savedTripStart" to 900f, "startBdistance" to 12))
        val repository = SharedPreferencesSettingsRepository(prefs)

        assertEquals(500f, repository.destinationOdometer)
        // a wrong type stops reading: the rest keeps DrivingActivity's initial values
        assertEquals(TripStart(900f, -1f, -1f), repository.tripStart)
    }
}
