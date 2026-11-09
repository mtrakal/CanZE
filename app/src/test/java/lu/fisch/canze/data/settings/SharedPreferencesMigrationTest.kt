package lu.fisch.canze.data.settings

import android.app.Application
import android.content.Context
import java.util.Locale
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.logging.NoOpLogger
import lu.fisch.canze.domain.settings.SettingKey
import lu.fisch.canze.domain.settings.SettingKeys
import lu.fisch.canze.ui.navigation.ScreenCatalog
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The app's settings move from the SharedPreferences file to the DataStore on the first read:
 * keys and types stay, the SharedPreferences keep nothing (no code may read them any more).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SharedPreferencesMigrationTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val io = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(Job() + io)

    @After
    fun tearDown() {
        scope.cancel()
        io.close()
    }

    @Test
    fun theSettingsMoveToTheDataStoreWithTheirTypes() {
        val old = context.getSharedPreferences(DataStoreSettingsRepository.FILE, Context.MODE_PRIVATE)
        old.edit()
            .putString("btDeviceName", "WiFi ELM327\n192.168.0.10:35000")
            .putString("btDeviceAddress", "WIFI:10.0.2.2:35000")
            .putString("btDeviceType", "ELM327Wifi")
            .putInt("carModel", CarInfo.CAR_SPRING.toInt())
            .putBoolean("securitySafeMode", false)
            .putInt("destOdo", 500) // an old version stored an integer
            .putFloat("savedTripStart", 900f)
            .putStringSet("loggingFields", setOf("5d7.0"))
            .putInt("buttonC0", 3)
            .putInt("displayStartupActivity", 16)
            .putBoolean("appOldSettingsMigrated", true)
            .commit()

        val settings = DataStoreSettingsRepository.create(context, NoOpLogger, scope)

        val stored = settings.load()
        assertEquals("WiFi ELM327\n192.168.0.10:35000", stored.deviceName)
        assertEquals("WIFI:10.0.2.2:35000", stored.deviceAddress)
        assertEquals("ELM327Wifi", stored.deviceType)
        assertEquals(CarInfo.CAR_SPRING.toInt(), stored.car)
        assertFalse(stored.safeDrivingMode)
        assertEquals(500f, settings.destinationOdometer)
        assertEquals(900f, settings.tripStart.savedTripStart)
        assertEquals(setOf("5d7.0"), settings[SettingKeys.loggingFields])
        // the old position 3 in the screens sorted by (English, upper case) title, and the old id 16
        val byTitle = ScreenKeysMigration.OLD_IDS.mapNotNull { ScreenCatalog.find(it) }
            .sortedBy { context.getString(it.title).uppercase(Locale.getDefault()) }
        assertEquals(byTitle[3].key, settings[SettingKeys.customScreens])
        assertEquals("tires", settings.startupScreen)
        assertEquals(null, settings[SettingKey.Number("buttonC0")])
        assertEquals(null, settings[SettingKey.Number("displayStartupActivity")])
        assertTrue(old.all.isEmpty())
    }

    @Test
    fun theKeysOfVeryOldVersionsAreConvertedToo() {
        context.getSharedPreferences(DataStoreSettingsRepository.FILE, Context.MODE_PRIVATE).edit()
            .putString("deviceName", "OBDII")
            .putString("car", "ZOE Q90")
            .putBoolean("optMiles", true)
            .commit()

        val settings = DataStoreSettingsRepository.create(context, NoOpLogger, scope)

        assertEquals("OBDII", settings.load().deviceName)
        assertEquals(CarInfo.CAR_ZOE_Q90.toInt(), settings.load().car)
        assertTrue(settings.load().milesMode)
        assertEquals(true, settings[SettingKeys.oldSettingsMigrated])
        assertEquals(null, settings[SettingKey.Text("car")])
    }
}
