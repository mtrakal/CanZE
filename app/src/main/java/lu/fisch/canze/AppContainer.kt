package lu.fisch.canze

import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.data.connection.ConnectionManager
import lu.fisch.canze.data.device.DeviceFactory
import lu.fisch.canze.data.dtc.DeviceDtcRepository
import lu.fisch.canze.data.firmware.AssetFirmwareDefinitions
import lu.fisch.canze.data.firmware.CsvFirmwareDump
import lu.fisch.canze.data.obd.AssetFrameDefinitions
import lu.fisch.canze.data.obd.DevicePollerControl
import lu.fisch.canze.data.obd.DeviceObdRepository
import lu.fisch.canze.data.settings.SharedPreferencesSettingsRepository
import lu.fisch.canze.data.settings.carFromCode
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.battery.ObserveBatteryUseCase
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.dtc.DtcRepository
import lu.fisch.canze.domain.firmware.FirmwareUseCase
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.AppMessages
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.domain.obd.FrameDefinitions
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.PollerControl
import lu.fisch.canze.domain.settings.SettingsRepository

/**
 * The app-wide objects in one place (composition root), created by [CanZeApplication].
 * `MainActivity.device` / `fields` delegate here; new code should get these passed in.
 *
 * [fields] and [ecus] are still the `Fields` / `Ecus` singletons, the container only hands them out.
 * [settings] are read on first use, so a container without an Android context (unit tests) works
 * as long as nobody asks for them.
 */
class AppContainer(
    settingsProvider: () -> SharedPreferences,
    val logger: Logger = AppLog,
    val messages: UserMessages = AppMessages,
) {
    val fields: Fields
        get() = Fields.instance

    val ecus: Ecus
        get() = Ecus.instance

    /** The configured dongle; null while none is configured. Set by `MainActivity.loadSettings`. */
    @Volatile
    var device: Device? = null

    val settings: SharedPreferences by lazy(settingsProvider)

    val settingsRepository: SettingsRepository by lazy { SharedPreferencesSettingsRepository(settings) }

    val deviceFactory: DeviceFactory by lazy {
        DeviceFactory(logger, messages, connectionRestart = { connectionManager.restart() })
    }

    val obdRepository: ObdRepository by lazy { DeviceObdRepository(device = { device }, logger = logger) }

    /** The car chosen in the settings (as last loaded by `MainActivity.loadSettings`). */
    val currentCar: () -> Car = { carFromCode(MainActivity.car) }

    val observeBattery: ObserveBatteryUseCase by lazy { ObserveBatteryUseCase(obdRepository, currentCar) }

    val dtcRepository: DtcRepository by lazy {
        DeviceDtcRepository(
            device = { device },
            obd = obdRepository,
            registerApplicationFields = { MainActivity.getInstance().registerApplicationFields() },
        )
    }

    val connectionManager: ConnectionManager by lazy {
        ConnectionManager(device = { device }, messages = messages, logger = logger)
    }

    /** Work that has to outlive a screen, e.g. restarting the poller after its ViewModel is cleared. */
    val backgroundScope: CoroutineScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.IO) }

    /** The car's frame definitions, for screens that decode one-off answers themselves. */
    val frameDefinitions: FrameDefinitions
        get() = AssetFrameDefinitions

    /** Stopping and restarting the poller for screens that send their own requests. */
    val pollerControl: PollerControl by lazy {
        DevicePollerControl(device = { device }, registerApplicationFields = { MainActivity.getInstance().registerApplicationFields() })
    }

    /** A new firmware query for each firmware screen (it remembers its CSV dump). */
    fun firmwareUseCase(): FirmwareUseCase = FirmwareUseCase(
        obd = obdRepository,
        frames = frameDefinitions,
        definitions = AssetFirmwareDefinitions,
        poller = pollerControl,
        dump = CsvFirmwareDump(messages, logger),
        messages = messages,
        debugMessage = { MainActivity.getInstance().dropDebugMessage(it) },
        logger = logger,
    )
}
