package lu.fisch.canze

import android.content.SharedPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.data.connection.ConnectionManager
import lu.fisch.canze.data.device.DeviceFactory
import lu.fisch.canze.data.dtc.DeviceDtcRepository
import lu.fisch.canze.data.news.GithubNewsRepository
import lu.fisch.canze.data.obd.DeviceObdRepository
import lu.fisch.canze.data.settings.SharedPreferencesRangeLossStore
import lu.fisch.canze.data.settings.SharedPreferencesSettingsRepository
import lu.fisch.canze.data.settings.carFromCode
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.auxbatt.ObserveAuxBattUseCase
import lu.fisch.canze.domain.battery.ObserveBatteryUseCase
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.charging.ObserveChargingGraphUseCase
import lu.fisch.canze.domain.clima.ObserveClimaTechUseCase
import lu.fisch.canze.domain.consumption.ObserveConsumptionUseCase
import lu.fisch.canze.domain.dash.ObserveDashUseCase
import lu.fisch.canze.domain.dtc.DtcRepository
import lu.fisch.canze.domain.leakcurrents.ObserveLeakCurrentsUseCase
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.AppMessages
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.domain.news.NewsRepository
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.range.ObserveRangeUseCase
import lu.fisch.canze.domain.range.RangeLossStore
import lu.fisch.canze.domain.settings.SettingsRepository

/**
 * The app-wide objects in one place (composition root), created by [CanZeApplication].
 * `MainActivity.device` / `fields` delegate here; new code should get these passed in.
 *
 * [fields] and [ecus] are still the `Fields` / `Ecus` singletons, the container only hands them out.
 * [settings] are read on first use, so a container without an Android context (unit tests) works
 * as long as nobody asks for them.
 */
class AppContainer(settingsProvider: () -> SharedPreferences, val logger: Logger = AppLog, val messages: UserMessages = AppMessages) {
    val fields: Fields
        get() = Fields.instance

    val ecus: Ecus
        get() = Ecus.instance

    private val deviceState = MutableStateFlow<Device?>(null)

    /** The configured dongle; null while none is configured. Set by `MainActivity.loadSettings`. */
    var device: Device?
        get() = deviceState.value
        set(value) {
            deviceState.value = value
        }

    /** Counts the reloads of the field definitions (`Fields.load` creates new `Field` objects). */
    private val definitionsState = MutableStateFlow(0)

    /** The field definitions were loaded again: polling flows look their fields up again. */
    fun definitionsReloaded() {
        definitionsState.update { it + 1 }
    }

    /**
     * [device], again after every [definitionsReloaded]: polling flows register their fields anew
     * when the settings create a new device or reload the definitions.
     */
    val pollingTarget: Flow<Device?> = combine(deviceState, definitionsState) { device, _ -> device }

    val settings: SharedPreferences by lazy(settingsProvider)

    val settingsRepository: SettingsRepository by lazy { SharedPreferencesSettingsRepository(settings) }

    val deviceFactory: DeviceFactory by lazy {
        DeviceFactory(logger, messages, connectionRestart = { connectionManager.restart() })
    }

    val obdRepository: ObdRepository by lazy {
        DeviceObdRepository(
            device = { device },
            devices = pollingTarget,
            logger = logger,
            // MainActivity's own application field (speed for the safe driving mode) may have been among them
            afterBackgroundFieldsRemoved = { MainActivity.getInstance().registerApplicationFields() },
        )
    }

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

    val newsRepository: NewsRepository by lazy { GithubNewsRepository() }

    val connectionManager: ConnectionManager by lazy {
        ConnectionManager(device = { device }, messages = messages, logger = logger)
    }

    val observeChargingGraph: ObserveChargingGraphUseCase by lazy { ObserveChargingGraphUseCase(obdRepository) }
    val observeLeakCurrents: ObserveLeakCurrentsUseCase by lazy { ObserveLeakCurrentsUseCase(obdRepository) }
    val observeDash: ObserveDashUseCase by lazy { ObserveDashUseCase(obdRepository) }
    val observeRange: ObserveRangeUseCase by lazy { ObserveRangeUseCase(obdRepository) }
    val rangeLoss: RangeLossStore by lazy { SharedPreferencesRangeLossStore({ settings }, logger) }
    val observeConsumption: ObserveConsumptionUseCase by lazy { ObserveConsumptionUseCase(obdRepository) }

    /** Miles instead of km (as last loaded by `MainActivity.loadSettings`). */
    val milesMode: () -> Boolean = { MainActivity.milesMode }

    val observeClimaTech: ObserveClimaTechUseCase by lazy { ObserveClimaTechUseCase(obdRepository, currentCar) }
    val observeAuxBatt: ObserveAuxBattUseCase by lazy { ObserveAuxBattUseCase(obdRepository) }
}
