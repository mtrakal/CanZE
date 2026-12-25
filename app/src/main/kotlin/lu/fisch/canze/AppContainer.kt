package lu.fisch.canze

import android.bluetooth.BluetoothManager as SystemBluetoothManager
import android.content.Context
import android.os.Build
import android.os.Environment
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.bluetooth.AndroidBluetoothManager
import lu.fisch.canze.bluetooth.BluetoothManager
import lu.fisch.canze.data.alldata.DeviceAllDataSource
import lu.fisch.canze.data.busrecord.DeviceBusMonitorPort
import lu.fisch.canze.data.connection.ConnectionManager
import lu.fisch.canze.data.coroutines.AppDispatchers
import lu.fisch.canze.data.ddt.FileDdtDefinitions
import lu.fisch.canze.data.device.DeviceFactory
import lu.fisch.canze.data.dtc.DeviceDtcRepository
import lu.fisch.canze.data.dump.DumpFile
import lu.fisch.canze.data.elmtest.DeviceDongleTestPort
import lu.fisch.canze.data.elmtest.FileDongleReports
import lu.fisch.canze.data.expert.FileExpertBackups
import lu.fisch.canze.data.firmware.AssetFirmwareDefinitions
import lu.fisch.canze.data.firmware.CsvFirmwareDump
import lu.fisch.canze.data.obd.AssetFrameDefinitions
import lu.fisch.canze.data.obd.DeviceObdRepository
import lu.fisch.canze.data.obd.DevicePollerControl
import lu.fisch.canze.data.obd.FieldsCatalog
import lu.fisch.canze.data.research.FileResearchDefinitions
import lu.fisch.canze.data.settings.SettingsRangeLossStore
import lu.fisch.canze.data.settings.carFromCode
import lu.fisch.canze.data.tires.FileTpmsSets
import lu.fisch.canze.database.CanzeDataSource
import lu.fisch.canze.devices.DemoDevice
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.alldata.AllDataSource
import lu.fisch.canze.domain.auxbatt.ObserveAuxBattUseCase
import lu.fisch.canze.domain.battery.ObserveBatteryUseCase
import lu.fisch.canze.domain.braking.ObserveBrakingUseCase
import lu.fisch.canze.domain.busrecord.RecordBusUseCase
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.charging.ObserveChargingGraphUseCase
import lu.fisch.canze.domain.charging.ObserveChargingHistoryUseCase
import lu.fisch.canze.domain.charging.ObserveChargingTechUseCase
import lu.fisch.canze.domain.charging.ObserveChargingUseCase
import lu.fisch.canze.domain.clima.ObserveClimaPlotsUseCase
import lu.fisch.canze.domain.clima.ObserveClimaTechUseCase
import lu.fisch.canze.domain.consumption.ObserveConsumptionPlotsUseCase
import lu.fisch.canze.domain.consumption.ObserveConsumptionUseCase
import lu.fisch.canze.domain.coroutines.DispatcherProvider
import lu.fisch.canze.domain.dash.ObserveDashUseCase
import lu.fisch.canze.domain.ddt.DdtBrowserUseCase
import lu.fisch.canze.domain.ddt.DdtDefinitions
import lu.fisch.canze.domain.ddt.DdtRequestUseCase
import lu.fisch.canze.domain.ddt.DdtWriteUseCase
import lu.fisch.canze.domain.driving.ObserveDrivingUseCase
import lu.fisch.canze.domain.dtc.DtcRepository
import lu.fisch.canze.domain.dump.DumpWriter
import lu.fisch.canze.domain.elmtest.DongleReportInfo
import lu.fisch.canze.domain.elmtest.DongleReports
import lu.fisch.canze.domain.elmtest.DongleSpeedRecorder
import lu.fisch.canze.domain.elmtest.DongleTestPort
import lu.fisch.canze.domain.expert.ExpertBackups
import lu.fisch.canze.domain.expert.ExpertConfigUseCase
import lu.fisch.canze.domain.fieldtest.ObserveFieldTestUseCase
import lu.fisch.canze.domain.firmware.FirmwareUseCase
import lu.fisch.canze.domain.heatmap.ObserveCellVoltagesUseCase
import lu.fisch.canze.domain.heatmap.ObserveCompartmentTemperaturesUseCase
import lu.fisch.canze.domain.home.ObserveHomeStatusUseCase
import lu.fisch.canze.domain.leakcurrents.ObserveLeakCurrentsUseCase
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.AppMessages
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.domain.obd.FieldCatalog
import lu.fisch.canze.domain.obd.FrameDefinitions
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.PollerControl
import lu.fisch.canze.domain.obd.StoredHistory
import lu.fisch.canze.domain.prediction.ObservePredictionUseCase
import lu.fisch.canze.domain.range.ObserveRangeUseCase
import lu.fisch.canze.domain.range.RangeLossStore
import lu.fisch.canze.domain.reports.ChargingCheckUseCase
import lu.fisch.canze.domain.reports.ClusterTestUseCase
import lu.fisch.canze.domain.reports.ServiceReportsUseCase
import lu.fisch.canze.domain.reports.TcuInspectionUseCase
import lu.fisch.canze.domain.research.ResearchUseCase
import lu.fisch.canze.domain.settings.DeviceTypes
import lu.fisch.canze.domain.settings.SettingsRepository
import lu.fisch.canze.domain.speedcontrol.ObserveSpeedcontrolUseCase
import lu.fisch.canze.domain.summary.ObserveSummaryUseCase
import lu.fisch.canze.domain.tires.ObserveTiresUseCase
import lu.fisch.canze.domain.tires.TpmsUseCase
import lu.fisch.canze.interfaces.ActiveTheme
import lu.fisch.canze.interfaces.ApplicationFieldsRegistrar
import lu.fisch.canze.interfaces.BluetoothIconHandler
import lu.fisch.canze.interfaces.DarkModeHandler
import lu.fisch.canze.interfaces.DebugConsole
import lu.fisch.canze.interfaces.ExternalStorage
import lu.fisch.canze.interfaces.SettingsReloader
import lu.fisch.canze.ui.ComposeMainActivity

/**
 * The app-wide objects in one place (composition root), created by [CanZeApplication].
 * [device] and [fields] are held here; new code should get these passed in.
 *
 * [fields] and [ecus] are still the `Fields` / `Ecus` singletons, the container only hands them out.
 * The [settingsRepository] is created on first use (its first read blocks once, see
 * `DataStoreSettingsRepository`), so a container without an Android context (unit tests) works
 * as long as nobody asks for it.
 */
class AppContainer(
    /** Creates the settings, given the application scope they write in. */
    settingsProvider: (CoroutineScope) -> SettingsRepository,
    val logger: Logger = AppLog,
    val messages: UserMessages = AppMessages,
    /** The dispatchers all coroutines of the app run on; a test passes its own. */
    val dispatchers: DispatcherProvider = AppDispatchers,
    /** The application context: strings and toasts for code without an Activity; null in unit tests. */
    val appContext: Context? = null,
    /** The phone's Bluetooth service (the adapter, BLE); null without Bluetooth and in unit tests. */
    val systemBluetoothManager: SystemBluetoothManager? = null,
) {
    /** The global settings state (car, modes, toast level). */
    val appState: AppState = AppState()

    /** The ComposeMainActivity while it exists (bound in its onCreate, unbound in its onDestroy). */
    private var mainActivity: ComposeMainActivity? = null

    /** Whether the activity is bound. Without one, the services below are null and the calls do nothing. */
    val activityBound: Boolean
        get() = mainActivity != null

    /** The services the ComposeMainActivity provides while it is bound. */
    val debugConsole: DebugConsole?
        get() = mainActivity
    val applicationFields: ApplicationFieldsRegistrar?
        get() = mainActivity
    val settingsReloader: SettingsReloader?
        get() = mainActivity
    val externalStorage: ExternalStorage?
        get() = mainActivity
    val activeTheme: ActiveTheme?
        get() = mainActivity
    val darkModeHandler: DarkModeHandler?
        get() = mainActivity
    val bluetoothIconHandler: BluetoothIconHandler?
        get() = mainActivity

    /** The next settings screen opens as the connection guide (the connection icon without a dongle); taken by that screen. */
    @Volatile
    var pendingConnectionGuide = false

    /** Runs [action] on the UI thread of the bound ComposeMainActivity; nothing happens without one or while it is finishing. */
    fun postToUi(action: () -> Unit) {
        val main = mainActivity ?: return
        if (main.isFinishing) return
        main.runOnUiThread { action() }
    }

    /** Called by ComposeMainActivity in onCreate. */
    fun bindActivity(main: ComposeMainActivity) {
        mainActivity = main
    }

    /** Called by ComposeMainActivity in onDestroy; ignored when another one was bound in the meantime. */
    fun unbindActivity(main: ComposeMainActivity) {
        if (mainActivity === main) mainActivity = null
    }

    /** Whether the CanZE folder may be written: permission granted and storage mounted. False without a bound activity. */
    fun isExternalStorageWritable(): Boolean = externalStorage?.isExternalStorageWritable == true

    /** The CanZE folder on the shared storage (created if missing); the path is the same with or without a bound activity. */
    fun externalFolder(): String {
        // moved to new data storage framework starting Android 10
        // On a Samsung J6 this returns /storage/emulated/0/Android/data/lu.fisch.canze/files/
        // Android 11+ (scoped storage) does not allow new folders in the storage root, but an
        // app may write its own files to Download without any permission
        val path = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "CanZE")
        } else {
            Environment.getExternalStoragePublicDirectory("CanZE")
        }
        path.mkdirs()
        return path.absolutePath + "/"
    }

    val fields: Fields
        get() = Fields.instance

    val ecus: Ecus
        get() = Ecus.instance

    private val deviceState = MutableStateFlow<Device?>(null)

    /** The configured dongle; null while none is configured. Set when the settings load. */
    var device: Device?
        get() = deviceState.value
        set(value) {
            value?.onFieldsCleared = fieldsCleared
            deviceState.value = value
        }

    /** Counts the reloads of the field definitions (`Fields.load` creates new `Field` objects). */
    private val definitionsState = MutableStateFlow(0)

    /** The field definitions were loaded again: polling flows look their fields up again. */
    fun definitionsReloaded() {
        definitionsState.update { it + 1 }
    }

    /** Counts `Device.clearFields` calls: the activity (pause, recreation, leaving a screen) dropped the polled fields. */
    private val clearsState = MutableStateFlow(0)

    private val fieldsCleared: () -> Unit = { clearsState.update { it + 1 } }

    /**
     * [device], again after every [definitionsReloaded] and every `Device.clearFields`: polling flows
     * register their fields anew when the settings create a new device, reload the definitions, or the
     * activity cleared the fields while the flows kept collecting (rotation to the HUD, a pause).
     */
    val pollingTarget: Flow<Device?> = combine(deviceState, definitionsState, clearsState) { device, _, _ -> device }

    /** The stored settings; the only access to them. */
    val settingsRepository: SettingsRepository by lazy { settingsProvider(backgroundScope) }

    /** The classic Bluetooth connection to the dongle (the SPP dongles and CanSee). */
    val bluetoothManager: BluetoothManager by lazy { AndroidBluetoothManager(systemBluetoothManager, backgroundScope, logger) }

    val deviceFactory: DeviceFactory by lazy {
        DeviceFactory(
            bluetoothManager,
            logger,
            messages,
            connectionRestart = { connectionManager.restart() },
            context = appContext,
            bluetooth = systemBluetoothManager,
        )
    }

    val obdRepository: ObdRepository by lazy {
        DeviceObdRepository(
            device = { device },
            dispatchers = dispatchers,
            devices = pollingTarget,
            logger = logger,
            // the activity's own application field (speed for the safe driving mode) may have been among them
            afterBackgroundFieldsRemoved = { applicationFields?.registerApplicationFields() },
        )
    }

    /** The car chosen in the settings (as last loaded from the settings). */
    val currentCar: () -> Car = { carFromCode(CarInfo.car) }

    val observeBattery: ObserveBatteryUseCase by lazy { ObserveBatteryUseCase(obdRepository, currentCar) }

    val dtcRepository: DtcRepository by lazy {
        DeviceDtcRepository(
            device = { device },
            dispatchers = dispatchers,
            obd = obdRepository,
            registerApplicationFields = { applicationFields?.registerApplicationFields() },
        )
    }

    val connectionManager: ConnectionManager by lazy {
        ConnectionManager(device = { device }, bluetooth = bluetoothManager, messages = messages, logger = logger)
    }

    /** The made-up dongle of the demo mode ([AppState.demoMode]); it reports its connection like a real one. */
    fun demoDevice(): Device = DemoDevice(logger, onConnectionChange = { connected ->
        if (connected) connectionManager.reportConnected() else connectionManager.reportDisconnected()
    })

    val observeChargingTech: ObserveChargingTechUseCase by lazy {
        ObserveChargingTechUseCase(
            obdRepository,
            currentCar,
            altFieldsMode = { appState.altFieldsMode },
            setFieldResolution = { sid, resolution -> fields.getBySID(sid)?.resolution = resolution },
        )
    }

    val observeChargingHistory: ObserveChargingHistoryUseCase by lazy { ObserveChargingHistoryUseCase(obdRepository, currentCar) }

    val observeCompartmentTemperatures: ObserveCompartmentTemperaturesUseCase by lazy { ObserveCompartmentTemperaturesUseCase(obdRepository) }

    val observeCellVoltages: ObserveCellVoltagesUseCase by lazy { ObserveCellVoltagesUseCase(obdRepository, currentCar) }

    val observeCharging: ObserveChargingUseCase by lazy { ObserveChargingUseCase(obdRepository, currentCar) }

    /** Work that has to outlive a screen, e.g. restarting the poller after its ViewModel is cleared. */
    val backgroundScope: CoroutineScope by lazy { CoroutineScope(SupervisorJob() + dispatchers.io) }

    /**
     * Connects and disconnects one after another, in the order asked (an activity pause, its resume, a lost
     * dongle): they block (joining the poller, closing sockets), so never on the main thread, and a slow
     * disconnect must not end after the connect that followed it.
     */
    val connectionLane: CoroutineDispatcher by lazy { dispatchers.io.limitedParallelism(1) }

    /** The car's frame definitions, for screens that decode one-off answers themselves. */
    val frameDefinitions: FrameDefinitions
        get() = AssetFrameDefinitions

    /** Stopping and restarting the poller for screens that send their own requests. */
    val pollerControl: PollerControl by lazy {
        DevicePollerControl(device = { device }, dispatchers = dispatchers, registerApplicationFields = { applicationFields?.registerApplicationFields() })
    }

    /** A new firmware query for each firmware screen (it remembers its CSV dump). */
    fun firmwareUseCase(): FirmwareUseCase = FirmwareUseCase(
        obd = obdRepository,
        frames = frameDefinitions,
        definitions = AssetFirmwareDefinitions(::definitionsReloaded),
        poller = pollerControl,
        dump = CsvFirmwareDump(messages, logger),
        messages = messages,
        debugMessage = { debugConsole?.dropDebugMessage(it) },
        logger = logger,
    )

    /** A new research session for each research screen (it remembers the field log setting). */
    fun researchUseCase(): ResearchUseCase =
        ResearchUseCase(obdRepository, FileResearchDefinitions(::definitionsReloaded, logger), pollerControl, messages)

    val observeTires: ObserveTiresUseCase by lazy { ObserveTiresUseCase(obdRepository) }

    /** Reading and writing the TPMS sensor ids through the BCM. */
    fun tpmsUseCase(): TpmsUseCase = TpmsUseCase(
        obd = obdRepository,
        frames = frameDefinitions,
        poller = pollerControl,
        sets = FileTpmsSets(logger),
        messages = messages,
        bcmFromId = { ecus.getByMnemonic("BCM")?.fromId ?: 0 },
        logger = logger,
    )

    /** The backups of the expert mode writes, in the app's files (the temp folder without a context: tests). */
    val expertBackups: ExpertBackups by lazy {
        FileExpertBackups(File(appContext?.filesDir ?: File(System.getProperty("java.io.tmpdir").orEmpty()), "expert_backups.json"), logger)
    }

    val expertConfigUseCase: ExpertConfigUseCase by lazy { ExpertConfigUseCase(obdRepository, expertBackups) }
    val serviceReportsUseCase: ServiceReportsUseCase by lazy { ServiceReportsUseCase(obdRepository) }
    val chargingCheckUseCase: ChargingCheckUseCase by lazy { ChargingCheckUseCase(dtcRepository) }
    val tcuInspectionUseCase: TcuInspectionUseCase by lazy { TcuInspectionUseCase(DdtRequestUseCase(obdRepository)) }
    val clusterTestUseCase: ClusterTestUseCase by lazy { ClusterTestUseCase(DdtRequestUseCase(obdRepository)) }
    val ddtDefinitions: DdtDefinitions by lazy { FileDdtDefinitions(FileDdtDefinitions.contentFiles(appContext?.contentResolver)) }
    val ddtBrowserUseCase: DdtBrowserUseCase by lazy { DdtBrowserUseCase(DdtRequestUseCase(obdRepository)) }

    /** The backups of the writes from imported DDT definitions, apart from the expert ones (they restore by DID). */
    val ddtWriteUseCase: DdtWriteUseCase by lazy {
        val dir = appContext?.filesDir ?: File(System.getProperty("java.io.tmpdir").orEmpty())
        DdtWriteUseCase(DdtRequestUseCase(obdRepository), FileExpertBackups(File(dir, "ddt_backups.json"), logger))
    }

    val observeBraking: ObserveBrakingUseCase by lazy { ObserveBrakingUseCase(obdRepository) }

    val observeChargingGraph: ObserveChargingGraphUseCase by lazy { ObserveChargingGraphUseCase(obdRepository) }
    val observeLeakCurrents: ObserveLeakCurrentsUseCase by lazy { ObserveLeakCurrentsUseCase(obdRepository) }
    val observeDash: ObserveDashUseCase by lazy { ObserveDashUseCase(obdRepository) }
    val observeRange: ObserveRangeUseCase by lazy { ObserveRangeUseCase(obdRepository) }
    val rangeLoss: RangeLossStore by lazy { SettingsRangeLossStore({ settingsRepository }, logger) }
    val observeConsumption: ObserveConsumptionUseCase by lazy { ObserveConsumptionUseCase(obdRepository) }
    val observeConsumptionPlots: ObserveConsumptionPlotsUseCase by lazy { ObserveConsumptionPlotsUseCase(obdRepository) }

    /** The field history the app keeps (about an hour), the start of the modern time plots. */
    val storedHistory: StoredHistory = StoredHistory { sid ->
        CanzeDataSource.instance?.getData(sid).orEmpty().mapNotNull { point -> point?.let { it.date to it.value } }
    }

    /** Miles instead of km (as last loaded from the settings). */
    val milesMode: () -> Boolean = { appState.milesMode }

    val observeDriving: ObserveDrivingUseCase by lazy { ObserveDrivingUseCase(obdRepository) }

    val observeSpeedcontrol: ObserveSpeedcontrolUseCase by lazy { ObserveSpeedcontrolUseCase(obdRepository) }

    /** Which fields the current car defines, and their units. */
    val fieldCatalog: FieldCatalog by lazy { FieldsCatalog(definitionsState.map { }) }

    val observeSummary: ObserveSummaryUseCase by lazy { ObserveSummaryUseCase(obdRepository, fieldCatalog) }
    val observeHomeStatus: ObserveHomeStatusUseCase by lazy { ObserveHomeStatusUseCase(obdRepository, fieldCatalog) }

    val observePrediction: ObservePredictionUseCase by lazy { ObservePredictionUseCase(obdRepository) }

    val observeFieldTest: ObserveFieldTestUseCase by lazy { ObserveFieldTestUseCase(obdRepository, fieldCatalog) }

    val allDataSource: AllDataSource by lazy {
        DeviceAllDataSource(
            device = { device },
            dispatchers = dispatchers,
            registerApplicationFields = { applicationFields?.registerApplicationFields() },
        )
    }

    val dongleTestPort: DongleTestPort by lazy {
        DeviceDongleTestPort(
            device = { device },
            connectionManager = connectionManager,
            reloadSettings = { settingsReloader?.reloadSettings() },
            spring = { CarInfo.isSpring },
            altFields = { appState.altFieldsMode },
        )
    }

    /** The dongle speed tests not sent yet (statistics per dongle model, to be uploaded later). */
    val dongleReports: DongleReports by lazy {
        FileDongleReports(File(appContext?.filesDir ?: File(System.getProperty("java.io.tmpdir").orEmpty()), "dongle_reports.json"), logger)
    }

    /** Keeps each measured dongle speed with the app, car, phone and dongle type (never the dongle's address). */
    val dongleSpeedRecorder: DongleSpeedRecorder by lazy {
        DongleSpeedRecorder(dongleReports, {
            val stored = settingsRepository.load()
            val bluetooth = stored.deviceType == DeviceTypes.ELM_327 || stored.deviceType == DeviceTypes.ELM_BLE
            DongleReportInfo(
                appVersion = BuildConfig.VERSION_NAME,
                car = stored.car,
                connection = stored.deviceType,
                dongleName = DongleReportInfo.dongleNameOf(stored.deviceName.takeIf { bluetooth }),
                phone = Build.MANUFACTURER + " " + Build.MODEL,
                androidSdk = Build.VERSION.SDK_INT,
            )
        })
    }

    /** The bus recorder (debug builds): listens to the bus through the ELM327, writes bus-<date>.txt. */
    val recordBusUseCase: RecordBusUseCase by lazy { RecordBusUseCase(DeviceBusMonitorPort({ device }, connectionManager), dumpWriter()) }

    /** A new dump file writer (one per screen that writes one). */
    fun dumpWriter(): DumpWriter = DumpFile(
        writable = { isExternalStorageWritable() },
        folder = { externalFolder() },
        logger = logger,
    )

    val observeClimaTech: ObserveClimaTechUseCase by lazy { ObserveClimaTechUseCase(obdRepository, currentCar) }
    val observeClimaPlots: ObserveClimaPlotsUseCase by lazy { ObserveClimaPlotsUseCase(obdRepository, currentCar) }
    val observeAuxBatt: ObserveAuxBattUseCase by lazy { ObserveAuxBattUseCase(obdRepository) }
}
