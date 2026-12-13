package lu.fisch.canze.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.shouldBe
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.driving.TripStart
import lu.fisch.canze.domain.driving.eco.EcoThresholds
import lu.fisch.canze.domain.home.HomeTab
import lu.fisch.canze.domain.logging.NoOpLogger
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.settings.AppSettings
import lu.fisch.canze.domain.settings.SettingKeys
import lu.fisch.canze.domain.settings.ThemeMode
import lu.fisch.canze.domain.settings.UiStyle

/** [DataStoreSettingsRepository]: the values and defaults of the old SharedPreferences readers, the snapshot and the writes. */
@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreSettingsRepositoryTest :
    ShouldSpec({
        should("use the defaults of loadSettings when nothing is stored") {
            inMemorySettings().load() shouldBe AppSettings(
                deviceName = null,
                deviceAddress = null,
                httpGatewayUrl = null,
                deviceType = "Arduino",
                safeDrivingMode = true,
                backgroundMode = false,
                milesMode = false,
                altFieldsMode = false,
                debugLog = SettingKeys.logsOnByDefault,
                fieldLog = SettingKeys.logsOnByDefault,
                toastLevel = MessageLevel.DONGLE,
                car = CarInfo.CAR_NONE.toInt(),
            )
        }

        should("read the stored values under the old keys") {
            val settings = inMemorySettings(
                mapOf(
                    "btDeviceName" to "Vgate",
                    "btDeviceAddress" to "BLE:AA:BB:CC:DD:EE:FF",
                    "btHttpGateway" to "http://gw",
                    "btDeviceType" to "ELM327Ble",
                    "securitySafeMode" to false,
                    "btUseBackgroundMode" to true,
                    "carUseMiles" to true,
                    "btUseIsotp" to true,
                    "loggingDebugLog" to true,
                    "loggingFieldLog" to true,
                    "displayToastLevel" to MessageLevel.DONGLE_AND_CAR.value,
                    "carModel" to CarInfo.CAR_SPRING.toInt(),
                ),
            )

            settings.load() shouldBe AppSettings(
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
                toastLevel = MessageLevel.DONGLE_AND_CAR,
                car = CarInfo.CAR_SPRING.toInt(),
            )
        }

        should("give null for a value of another type") {
            val settings = inMemorySettings(mapOf("carModel" to "2"))

            settings[SettingKeys.carModel] shouldBe null
            settings.load().car shouldBe CarInfo.CAR_NONE.toInt()
        }

        should("store and read back the app version and the disclaimer") {
            val dataStore = InMemoryDataStore()
            val settings = inMemorySettings(dataStore = dataStore)

            settings.appVersion shouldBe ""
            settings.disclaimerSeen shouldBe false
            settings.appVersion = "1.68"
            settings.disclaimerSeen = true

            settings.appVersion shouldBe "1.68"
            settings.disclaimerSeen shouldBe true
            inMemorySettings(dataStore = InMemoryDataStore(dataStore.data.value)).appVersion shouldBe "1.68"
        }

        should("read the theme by its key, the system one for none or an unknown key") {
            inMemorySettings().themeMode shouldBe ThemeMode.SYSTEM
            inMemorySettings(mapOf("displayThemeMode" to "light")).themeMode shouldBe ThemeMode.LIGHT
            inMemorySettings(mapOf("displayThemeMode" to "dynamic")).themeMode shouldBe ThemeMode.DYNAMIC
            inMemorySettings(mapOf("displayThemeMode" to "bogus")).themeMode shouldBe ThemeMode.SYSTEM
            inMemorySettings(mapOf("displayThemeMode" to 2)).themeMode shouldBe ThemeMode.SYSTEM
        }

        should("read the eco limits through coerced, the defaults for none or a value of another type") {
            inMemorySettings().ecoThresholds shouldBe EcoThresholds.DEFAULT
            inMemorySettings(mapOf("drivingEcoLimitKw" to 25, "drivingHighLimitKw" to 60)).ecoThresholds shouldBe EcoThresholds(25, 60)
            inMemorySettings(mapOf("drivingEcoLimitKw" to 30, "drivingHighLimitKw" to 20)).ecoThresholds shouldBe EcoThresholds(30, 35)
            inMemorySettings(mapOf("drivingEcoLimitKw" to "x", "drivingHighLimitKw" to 2.0f)).ecoThresholds shouldBe EcoThresholds.DEFAULT
        }

        should("read the UI style by its key, the modern one for none, an unknown key or a number") {
            inMemorySettings().uiStyle shouldBe UiStyle.MODERN
            inMemorySettings(mapOf("displayUiStyle" to "classic")).uiStyle shouldBe UiStyle.CLASSIC
            inMemorySettings(mapOf("displayUiStyle" to "modern")).uiStyle shouldBe UiStyle.MODERN
            inMemorySettings(mapOf("displayUiStyle" to "bogus")).uiStyle shouldBe UiStyle.MODERN
            inMemorySettings(mapOf("displayUiStyle" to 0)).uiStyle shouldBe UiStyle.MODERN
        }

        should("read no startup screen as null and no tab as null, also a screen stored as a number") {
            val settings = inMemorySettings(mapOf("displayStartupScreen" to 3))

            settings.startupScreen shouldBe null
            settings.startupTab shouldBe null
            inMemorySettings(mapOf("displayStartupScreen" to "tires", "displayStartupTab" to "main")).let {
                it.startupScreen shouldBe "tires"
                it.startupTab shouldBe HomeTab.MAIN
            }
        }

        should("read an unknown or mistyped startup tab as none") {
            inMemorySettings(mapOf("displayStartupTab" to "bogus")).startupTab shouldBe null
            inMemorySettings(mapOf("displayStartupTab" to 1)).startupTab shouldBe null
        }

        should("read the toast level by its stored value, an unknown or mistyped one as the default") {
            MessageLevel.entries.forEach {
                inMemorySettings(mapOf("displayToastLevel" to it.value)).load().toastLevel shouldBe it
            }
            inMemorySettings(mapOf("displayToastLevel" to 7)).load().toastLevel shouldBe MessageLevel.DEFAULT
            inMemorySettings(mapOf("displayToastLevel" to -1)).load().toastLevel shouldBe MessageLevel.DEFAULT
            inMemorySettings(mapOf("displayToastLevel" to "1")).load().toastLevel shouldBe MessageLevel.DEFAULT
        }

        should("keep the driving values and read the old types as DrivingActivity") {
            val settings = inMemorySettings()
            settings.destinationOdometer shouldBe 0f
            settings.tripStart shouldBe TripStart(0f, 0f, 0f)

            settings.destinationOdometer = 1234.5f
            settings.tripStart = TripStart(900f, 12f, 3f)

            settings.destinationOdometer shouldBe 1234.5f
            settings.tripStart shouldBe TripStart(900f, 12f, 3f)

            // an old version stored the destination as an integer
            val old = inMemorySettings(mapOf("destOdo" to 500, "savedTripStart" to 900f, "startBdistance" to 12))
            old.destinationOdometer shouldBe 500f
            // a wrong type stops reading: the rest keeps DrivingActivity's initial values
            old.tripStart shouldBe TripStart(900f, -1f, -1f)
        }

        should("replace a value of another type when writing") {
            val settings = inMemorySettings(mapOf("destOdo" to 500))

            settings.destinationOdometer = 7f

            settings.destinationOdometer shouldBe 7f
            settings[SettingKeys.destinationOdometer] shouldBe 7f
        }

        should("keep the range loss as RangeActivity, 10 % without one") {
            val settings = inMemorySettings()
            val store = SettingsRangeLossStore({ settings }, NoOpLogger)

            store.load() shouldBe 10
            store.save(25)

            store.load() shouldBe 25
            settings[SettingKeys.rangeLoss] shouldBe 25
        }

        should("remove and clear settings") {
            val settings = inMemorySettings(mapOf("btDeviceName" to "Vgate", "carModel" to 2))

            settings.edit { remove(SettingKeys.deviceName) }
            settings[SettingKeys.deviceName] shouldBe null
            settings[SettingKeys.carModel] shouldBe 2

            settings.edit { clear() }
            settings[SettingKeys.carModel] shouldBe null
        }

        should("show an edit at once and write it in the background, in order") {
            runTest {
                val dataStore = InMemoryDataStore()
                val writer = TestScope(StandardTestDispatcher(testScheduler))
                val settings = DataStoreSettingsRepository(dataStore, dataStore.data.value, writer, NoOpLogger)

                settings.edit { this[SettingKeys.carModel] = 1 }
                settings.edit { this[SettingKeys.carModel] = 2 }
                settings.edit { this[SettingKeys.deviceName] = "Vgate" }

                // readers see the change before it is written
                settings[SettingKeys.carModel] shouldBe 2
                dataStore.data.value.setting("carModel") shouldBe null

                writer.advanceUntilIdle()
                dataStore.data.value.setting("carModel") shouldBe 2
                dataStore.data.value.setting("btDeviceName") shouldBe "Vgate"
                writer.cancel()
            }
        }

        should("emit the settings again after a change of them") {
            runTest(UnconfinedTestDispatcher()) {
                val settings = inMemorySettings()
                val seen = mutableListOf<Int>()
                backgroundScope.launch { settings.settings.collect { seen += it.car } }

                settings.edit { this[SettingKeys.carModel] = CarInfo.CAR_X10PH2.toInt() }
                // not part of AppSettings: no new emission
                settings.appVersion = "1.68"

                seen shouldBe listOf(CarInfo.CAR_NONE.toInt(), CarInfo.CAR_X10PH2.toInt())
            }
        }

        should("write a DataStore file that a new repository reads back") {
            val file = File(tempdir(), "settings.preferences_pb")
            fun repository(scope: CoroutineScope): DataStoreSettingsRepository {
                val dataStore = PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
                return DataStoreSettingsRepository(dataStore, DataStoreSettingsRepository.firstRead(dataStore, NoOpLogger), scope, NoOpLogger)
            }

            val io = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
            val first = CoroutineScope(Job() + io)
            val settings = repository(first)
            settings.edit {
                this[SettingKeys.deviceAddress] = "WIFI:10.0.2.2:35000"
                this[SettingKeys.loggingFields] = setOf("5d7.0", "7ec.623206.24")
            }
            // the write runs in the background
            awaitWritten(file)
            first.cancel()

            val second = CoroutineScope(Job() + io)
            val reread = repository(second)
            reread[SettingKeys.deviceAddress] shouldBe "WIFI:10.0.2.2:35000"
            reread[SettingKeys.loggingFields] shouldBe setOf("5d7.0", "7ec.623206.24")
            second.cancel()
            io.close()
        }
    })

/** Waits (up to 5 s) until the DataStore has written [file]. */
private suspend fun awaitWritten(file: File) {
    repeat(WAIT_STEPS) {
        if (file.length() > 0) return
        delay(WAIT_STEP_MS)
    }
    error("$file was not written")
}

private const val WAIT_STEPS = 100
private const val WAIT_STEP_MS = 50L
