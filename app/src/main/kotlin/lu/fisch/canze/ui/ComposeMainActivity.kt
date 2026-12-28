package lu.fisch.canze.ui

import android.app.AlertDialog
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.content.res.Resources.Theme
import android.hardware.usb.UsbManager
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.Menu
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.activities.SystemUiCompat
import lu.fisch.canze.androidauto.CanZeCarScreen
import lu.fisch.canze.bluetooth.cancelConnect
import lu.fisch.canze.classes.AppToast
import lu.fisch.canze.classes.DataLogger
import lu.fisch.canze.classes.SafeDriving
import lu.fisch.canze.data.connection.ConnectionManager
import lu.fisch.canze.data.device.DeviceFactory
import lu.fisch.canze.database.CanzeDataSource
import lu.fisch.canze.domain.car.CarDetection
import lu.fisch.canze.domain.car.DetectCarUseCase
import lu.fisch.canze.domain.elmtest.CheckDongleUseCase
import lu.fisch.canze.domain.elmtest.DongleCheck
import lu.fisch.canze.domain.home.HomeTab
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.messages.AppMessages
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.settings.ThemeMode
import lu.fisch.canze.domain.settings.UiStyle
import lu.fisch.canze.interfaces.ActiveTheme
import lu.fisch.canze.interfaces.ApplicationFieldsRegistrar
import lu.fisch.canze.interfaces.BluetoothIconHandler
import lu.fisch.canze.interfaces.DarkModeHandler
import lu.fisch.canze.interfaces.DebugConsole
import lu.fisch.canze.interfaces.ExternalStorage
import lu.fisch.canze.interfaces.SettingsReloader
import lu.fisch.canze.ui.components.OverflowItem
import lu.fisch.canze.ui.components.PollerHaltedHost
import lu.fisch.canze.ui.home.HomeButton
import lu.fisch.canze.ui.home.HomeRoute
import lu.fisch.canze.ui.home.ModernHomeRoute
import lu.fisch.canze.ui.main.AppFieldRegistrar
import lu.fisch.canze.ui.main.AppSettingsLoader
import lu.fisch.canze.ui.main.BluetoothIconActions
import lu.fisch.canze.ui.main.BluetoothLossReceiver
import lu.fisch.canze.ui.main.BluetoothSetup
import lu.fisch.canze.ui.main.DebugConsoleHolder
import lu.fisch.canze.ui.main.MainViewModel
import lu.fisch.canze.ui.main.PermissionController
import lu.fisch.canze.ui.main.enableBluetoothIntent
import lu.fisch.canze.ui.navigation.CanzeNavigation
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.navigation.ScreenCatalog
import lu.fisch.canze.ui.navigation.ScreenNavigator
import lu.fisch.canze.ui.navigation.Screens
import lu.fisch.canze.ui.navigation.ShortcutAction
import lu.fisch.canze.ui.navigation.StyledEntry
import lu.fisch.canze.ui.navigation.shortcutAction
import lu.fisch.canze.ui.navigation.shortcutGroups
import lu.fisch.canze.ui.onboarding.OnboardingRoute
import lu.fisch.canze.ui.onboarding.OnboardingViewModel
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.widgets.WidgetHost

/**
 * The single activity of CanZE and its launcher: the main menu ([Screen.Home], with its Compose
 * app bar) and every other screen live on one Navigation 3 back stack. It owns the app lifecycle
 * that the old main activity had: permissions, the Bluetooth receiver, settings loading, dark mode,
 * starting and stopping the device.
 *
 * Connection handling as `CanzeActivity` had: a screen connects the dongle when it opens,
 * disconnects when the app goes to the background (unless Bluetooth background mode or Android Auto
 * keep it) and reconnects when it comes back. The main menu stops the Bluetooth connection when
 * the app goes to the background. Opening the settings stops it too and loads the settings again
 * when they close.
 */
@Suppress("TooManyFunctions")
class ComposeMainActivity :
    ComponentActivity(),
    WidgetHost,
    PollerHaltedHost,
    ActiveTheme,
    DarkModeHandler,
    BluetoothIconHandler,
    SettingsReloader,
    ExternalStorage,
    DebugConsole by DebugConsoleHolder(),
    ApplicationFieldsRegistrar by AppFieldRegistrar() {
    private val container get() = CanZeApplication.container
    private val connection: ConnectionManager get() = container.connectionManager

    private lateinit var viewModel: MainViewModel
    private var dataLogger: DataLogger? = null
    private val settingsLoader = AppSettingsLoader(this) { dataLogger }
    private val iconActions = BluetoothIconActions { settingsLoader.load() }
    private val enableBluetooth = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    private val bluetoothSetup = BluetoothSetup(container.bluetoothManager, { isHomeVisible }, { enableBluetooth.launch(enableBluetoothIntent()) })
    private val permissions = PermissionController(this, usesWifi = ::usesWifiDongle) { bluetoothSetup.configureBluetoothManager() }

    /** The configured device is the WiFi dongle (needs the local network permission on Android 17+). */
    private fun usesWifiDongle(): Boolean {
        val factory = container.deviceFactory
        return container.device != null && factory.kindOf(container.settingsRepository.load()) == DeviceFactory.Kind.ELM327_WIFI
    }
    private val lossReceiver = BluetoothLossReceiver { isFinishing }
    private val navigator = ScreenNavigator(onOpened = ::entryOpened, onClosed = ::entryClosed)

    /** Between resume and pause. */
    private var resumed = false

    /** The main menu is shown (not paused, no screen on top): after a connect the device resets its fields. */
    private val isHomeVisible get() = resumed && navigator.entry == null

    /** A screen was opened from the main menu: the menu pausing must not stop the connection. */
    private var leaveBluetoothOn = false

    /** The screen disconnected itself in onPause and reconnects in onResume. */
    private var leftOnItsOwn = false

    /** A widget was opened full screen: keep the connection (as `CanzeActivity`). */
    override var widgetClicked: Boolean = false

    /** A screen halted the poller (firmware): keep the connection as it is on pause. */
    override var pollerHalted: Boolean = false

    /** The theme setting; Compose reads it, [handleDarkMode] updates it. */
    private var themeMode by mutableStateOf(ThemeMode.DEFAULT)

    /** The screen style setting; [handleDarkMode] refreshes it with the theme (the settings save calls it). */
    private var uiStyle by mutableStateOf(UiStyle.DEFAULT)

    /** The night mode of this activity's configuration: true dark, false light, null the system's ([attachBaseContext]). */
    private var appliedNight: Boolean? = null

    override var localTheme: Theme? = null
        get() = field ?: theme // we can't do better than this

    /** The theme setting forces dark or light on the configuration, so resources, dialogs and Compose all follow it. */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        val night = container.settingsRepository.themeMode.forcedNight
        appliedNight = night
        if (night != null) applyOverrideConfiguration(nightConfiguration(newBase.resources.configuration, night))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // always create an instance
        container.bindActivity(this)
        handleDarkMode()
        dataLogger = DataLogger()
        AppLog.d("MainActivity: onCreate")
        super.onCreate(savedInstanceState)
        viewModel = ViewModelProvider(this)[MainViewModel::class.java]

        // Messages from the device layer are toasts on whatever screen is open: collect for the whole lifetime
        lifecycleScope.launch {
            AppMessages.messages.collect { showUserMessage(it) }
        }

        if (!viewModel.onboardingChecked) {
            viewModel.onboardingChecked = true
            viewModel.onboarding = OnboardingViewModel.needed(container.settingsRepository)
        }
        showContent()
        SystemUiCompat.applySafeSystemBars(this)
        if (savedInstanceState == null) openRequestedScreen(intent)

        // open the database
        CanzeDataSource.getInstance(baseContext).open()
        // cleanup
        CanzeDataSource.instance?.cleanUp()

        // setup cleaning (once every hour)
        Handler(Looper.getMainLooper()).postDelayed({ CanzeDataSource.instance?.cleanUp() }, CLEANUP_DELAY_MS)

        // register for bluetooth changes
        registerReceiver(lossReceiver, IntentFilter(BluetoothDevice.ACTION_ACL_DISCONNECTED))

        // load fields from static code
        AppLog.d("Loaded fields: " + container.fields.size())
        container.backgroundScope.launch {
            AppLog.d("Loading fields last field values from database")
            val fields = container.fields
            for (i in 0..<fields.size()) {
                val field = fields.get(i)
                field?.setCalculatedValue(CanzeDataSource.instance?.getLast(field.sID) ?: Double.NaN)
            }
            AppLog.d("Loading fields last field values from database (done)")
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // singleTask: a plugged-in USB dongle reuses this instance; the screens above the menu are closed (as the old task did)
        if (!openRequestedScreen(intent) && intent.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) navigator.popToHome()
    }

    /** Plan 4 (AD.7): Ctrl+1 to Ctrl+5 the bar items (blocked like the bar while driving in safe mode), Alt+Left back. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val modern = uiStyle == UiStyle.MODERN
        val action = shortcutAction(keyCode, event.isCtrlPressed, event.isAltPressed, event.isShiftPressed, modern)
            ?: return super.onKeyDown(keyCode, event)
        if (event.repeatCount == 0) {
            when (action) {
                is ShortcutAction.Open -> if (SafeDriving.isSafe) navigator.open(action.item.screen)
                ShortcutAction.Back -> onBackPressedDispatcher.onBackPressed()
            }
        }
        return true
    }

    override fun onProvideKeyboardShortcuts(data: MutableList<KeyboardShortcutGroup>, menu: Menu?, deviceId: Int) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        data += shortcutGroups(this, uiStyle == UiStyle.MODERN)
    }

    override fun onStart() {
        super.onStart()
        bluetoothSetup.configureDirectConnectionListener()
        // the onboarding asks for the permissions on its own step
        if (viewModel.onboarding) return
        permissions.check()
        if (permissions.hasBluetoothAccess()) bluetoothSetup.configureBluetoothManager()
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        container.activeTheme?.localTheme = theme
        val entry = navigator.entry
        if (entry == null) homeResume() else screenResume(entry)
    }

    override fun onPause() {
        resumed = false
        val entry = navigator.entry
        if (entry == null) homePause() else screenPause(entry)
        super.onPause()
    }

    override fun onDestroy() {
        AppLog.d("MainActivity: onDestroy")
        dataLogger?.destroy() // clean up

        onConnectionLane {
            container.device?.let { device ->
                // stop the device nicely
                device.stopAndJoin()
                device.clearFields()
                // USB / WiFi are not disconnected by stopAndJoin
                if (!device.usesBluetoothManager()) device.disconnect()
            }
            // disconnect the bluetooth
            container.bluetoothManager.disconnect()
        }

        // un-register for bluetooth changes
        unregisterReceiver(lossReceiver)
        container.unbindActivity(this)
        super.onDestroy()
    }

    /**
     * Connects or disconnects off the main thread (it waits for the poller: an ANR in onPause), in turn
     * with the other connection changes, also those of the next activity after a rotation.
     */
    private fun onConnectionLane(block: () -> Unit) {
        container.backgroundScope.launch(container.connectionLane) { block() }
    }

    // ----- the main menu: what the old main activity did in onResume / onPause -----

    private fun homeResume() {
        // remove progress spinners, show the current custom buttons
        viewModel.busy = false
        viewModel.rebuildMenu()

        if (!leaveBluetoothOn) {
            connection.reportDisconnected()
            onConnectionLane { reloadBluetooth() }
        }

        // the first start shows the onboarding instead of the menu; the startup screen waits for it
        if (viewModel.onboarding) return
        val settings = container.settingsRepository

        // do we need to start another default screen (but leave the menu in the stack)? Once per start.
        if (!viewModel.startupHandled) {
            viewModel.startupHandled = true
            val startTab = settings.startupTab
            if (startTab != null) {
                // switch to the proper tab
                viewModel.showTab(startTab)
                // if also another screen is to be started
                ScreenCatalog.find(settings.startupScreen)?.let { openScreen(it.screen) }
            }
        }
    }

    private fun reloadBluetooth() {
        // re-load the settings. It will do a device.initConnection (start poller if there is a connection)
        settingsLoader.load()
        connection.connect(initConnection = false)
    }

    private fun homePause() {
        // stop here if BT should stay on! (also while Android Auto shows CanZE: the phone is usually locked then)
        if (container.appState.bluetoothBackgroundMode || CanZeCarScreen.isActive) return
        if (!leaveBluetoothOn) {
            container.device?.clearFields()
            AppLog.d("MainActivity.onPause: stopping BT")
            onConnectionLane { connection.disconnect(reset = true) }
        }
    }

    // ----- the screens: what the old ComposeMainActivity did -----

    private fun screenResume(entry: Screen) {
        if (entry.needsConnection && leftOnItsOwn && !widgetClicked) {
            onConnectionLane { connection.connect() }
            leftOnItsOwn = false
        }
        widgetClicked = false
    }

    private fun screenPause(entry: Screen) {
        // stop here if the screen has halted the poller (`CanzeActivity.doReStartQueueOnResume`)
        if (pollerHalted) return
        // stop here if the connection should stay up (also while Android Auto shows CanZE)
        if (!entry.needsConnection || container.appState.bluetoothBackgroundMode || CanZeCarScreen.isActive) return
        if (!isFinishing && !widgetClicked) onConnectionLane { connection.disconnect(reset = false) }
        if (!widgetClicked) leftOnItsOwn = true
    }

    /** A screen came on top of the menu (the menu "paused", the screen "created"). */
    private fun entryOpened(screen: Screen) {
        // a page of the modern menu (bar, swipe) is opened from the menu like a tapped button
        if (navigator.page == screen) leaveBluetoothOn = true
        homePause()
        leftOnItsOwn = false
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // the old widgets resolve theme colours with the theme of the screen on top
        container.activeTheme?.localTheme = theme
        if (screen.needsConnection) connection.ensureConnected()
    }

    /** The screen above the menu was left (the menu "resumes", the screen is "destroyed"). */
    private fun entryClosed(screen: Screen) {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        leaveBluetoothOn = false
        leftOnItsOwn = false
        widgetClicked = false
        if (screen == Screen.Settings) {
            // the settings changed: load them, connect again
            settingsLoader.load()
            permissions.check() // the device may have become the WiFi dongle: local network permission
            if (resumed) homeResume()
        } else if (screen.needsConnection) {
            // leaving the screens: the main menu polls only the application fields again
            container.device?.clearFields()
        }
    }

    private fun openScreen(screen: Screen) {
        leaveBluetoothOn = true
        navigator.open(screen)
    }

    private fun openRequestedScreen(intent: Intent?): Boolean {
        val screen = Screens.byId(intent?.getStringExtra(EXTRA_SCREEN))?.takeIf { it != Screen.Home } ?: return false
        openScreen(screen)
        return true
    }

    /** A menu button was tapped (as the fragments' activateButton). */
    private fun openHomeButton(button: HomeButton) {
        button.screen?.let(::openHomeScreen)
    }

    /** A screen from the home menu: not while driving in the safe driving mode, only with a dongle set. */
    private fun openHomeScreen(screen: Screen) {
        if (!SafeDriving.isSafe) return
        if (container.device == null) {
            AppToast.toast(MessageLevel.ALWAYS, R.string.toast_AdjustSettings)
            return
        }
        openScreen(screen)
    }

    /** The onboarding on the first start, else the screens. */
    private fun showContent() = setContent {
        if (viewModel.onboarding) {
            ModernTheme(themeMode) {
                OnboardingRoute(onDone = ::finishOnboarding, onCloseApp = ::finishAndRemoveTask, detectCar = ::detectCar, checkDongle = ::checkDongle)
            }
            return@setContent
        }
        CanzeTheme(themeMode) {
            CanzeNavigation(
                start = Screen.Home,
                canNavigate = { SafeDriving.isSafe }, // no navigation while driving in safe mode
                onExit = { finish() },
                onExitHint = { AppToast.toast(MessageLevel.ALWAYS, R.string.toast_BackAgainToExit) },
                onBluetoothClick = { onConnectionIconClick() },
                navigator = navigator,
                uiStyle = uiStyle,
                themeMode = themeMode,
                home = {
                    val classic: @Composable () -> Unit = {
                        HomeRoute(
                            viewModel,
                            menuItems = homeMenuItems(),
                            onBluetoothClick = { onConnectionIconClick() },
                            onOpen = ::openHomeButton,
                        )
                    }
                    StyledEntry(uiStyle, themeMode, classic) {
                        ModernHomeRoute(
                            viewModel,
                            menuItems = homeMenuItems(),
                            onBluetoothClick = { onConnectionIconClick() },
                            onOpen = ::openHomeScreen,
                        )
                    }
                },
            )
        }
    }

    /** The car step of the onboarding: connect the dongle just saved and ask the car which model it is. */
    private suspend fun detectCar(): CarDetection = DetectCarUseCase(container.obdRepository, ::connectForDetection)()

    /** The dongle step of the onboarding: connect the dongle and measure its speed (kept for the dongle statistics). */
    private suspend fun checkDongle(): DongleCheck =
        CheckDongleUseCase(container.dongleTestPort, container.dongleSpeedRecorder, container.dispatchers, ::connectForDetection)()

    /** Loads the dongle saved on the connection step and waits for it (the connection runs on the connection lane). */
    private suspend fun connectForDetection(): Boolean {
        withContext(container.dispatchers.main) {
            settingsLoader.load()
            if (permissions.hasBluetoothAccess()) bluetoothSetup.configureBluetoothManager()
            // a classic Bluetooth connect blocks (one socket type after another): never on the main thread
            if (container.device?.isConnected != true) onConnectionLane { container.connectionManager.connect() }
        }
        return withTimeoutOrNull(DETECT_CONNECT_TIMEOUT_MS) {
            while (container.device?.isConnected != true) delay(DETECT_CONNECT_POLL_MS)
            true
        } ?: false
    }

    /** The first start is done: load the car and the dongle, set Bluetooth up and show the home screen. */
    private fun finishOnboarding() {
        viewModel.onboarding = false
        settingsLoader.load()
        viewModel.rebuildMenu()
        permissions.check() // a WiFi dongle needs the local network permission
        if (permissions.hasBluetoothAccess()) bluetoothSetup.configureBluetoothManager()
        if (resumed) homeResume()
    }

    /** The connection icon without a dongle chosen asks for one; with one it (re)connects. */
    private fun onConnectionIconClick() {
        val chosen = container.appState.demoMode || container.deviceFactory.isConfigured(container.settingsRepository.load())
        if (chosen) {
            iconActions.onBluetoothIconClick()
        } else {
            runOnUiThread { openSettings(connectionGuide = true) }
        }
    }

    private fun openSettings(connectionGuide: Boolean = false) {
        if (!SafeDriving.isSafe) return
        // display the spinner
        viewModel.busy = true
        // a connect still trying (dongle out of range) would keep the lane, and so the settings, for half a minute
        container.bluetoothManager.cancelConnect()
        onConnectionLane {
            container.device?.let { device ->
                // stop the BT device
                device.stopAndJoin()
                device.clearFields()
                // USB / WiFi are not disconnected by stopAndJoin
                if (!device.usesBluetoothManager()) device.disconnect()
                container.bluetoothManager.disconnect()
            }
            // load the screen
            permissions.check()
            // the guide lists USB, WiFi and the BLE scan without the permission (the request is on screen)
            if (!connectionGuide && !permissions.hasBluetoothAccess()) {
                AppToast.toast(
                    MessageLevel.ALWAYS,
                    "Can't open settings without having the permission to use bluetooth. Sorry!",
                )
            } else {
                runOnUiThread {
                    container.pendingConnectionGuide = connectionGuide
                    navigator.open(Screen.Settings)
                }
            }
        }
    }

    private fun homeMenuItems(): List<OverflowItem> = buildList {
        // the tabs exist in the classic style only; the modern home has groups
        if (uiStyle != UiStyle.MODERN) {
            add(OverflowItem(getString(R.string.menu_Main)) { viewModel.showTab(HomeTab.MAIN) })
            add(OverflowItem(getString(R.string.menu_Technical)) { viewModel.showTab(HomeTab.TECHNICAL) })
            add(OverflowItem(getString(R.string.menu_Experimental)) { viewModel.showTab(HomeTab.EXPERIMENTAL) })
            add(OverflowItem(getString(R.string.menu_Custom)) { viewModel.showTab(HomeTab.CUSTOM) })
        }
        add(OverflowItem(getString(R.string.action_settings), R.drawable.ic_settings) { openSettings() })
        // Demo for Android auto, when we don't have real data from vehicle; force crash: debug builds only
        if (BuildConfig.DEBUG) {
            add(OverflowItem(getString(if (viewModel.demoActive) R.string.menu_demo_stop else R.string.menu_demo), R.drawable.ic_play) { toggleDemo() })
            add(OverflowItem("Force crash", R.drawable.ic_bug) { showForceCrash() })
        }
    }

    /**
     * The demo mode: the dongle is dropped and a `DemoDevice` makes up values for every field the
     * screens poll. The values are kept out of the history database and the logs; switching it off
     * puts the stored last values back and connects the configured dongle again.
     */
    private fun toggleDemo() {
        viewModel.busy = true
        container.bluetoothManager.cancelConnect()
        onConnectionLane {
            container.device?.let { device ->
                device.stopAndJoin()
                device.clearFields()
                device.disconnect()
            }
            container.bluetoothManager.disconnect()
            val start = !container.appState.demoMode
            if (start) {
                container.appState.demoMode = true
            } else {
                // still in demo mode: putting the stored values back writes nothing to the history
                val fields = container.fields
                for (i in 0..<fields.size()) {
                    val field = fields.get(i)
                    field?.setCalculatedValue(CanzeDataSource.instance?.getLast(field.sID) ?: Double.NaN)
                }
                container.appState.demoMode = false
            }
            runOnUiThread {
                Toast.makeText(this, if (start) R.string.demo_started else R.string.demo_stopped, Toast.LENGTH_SHORT).show()
                viewModel.demoActive = start
                viewModel.busy = false
            }
            // the settings create the demo device or the configured dongle, then it connects
            reloadBluetooth()
        }
    }

    private fun showForceCrash() {
        val alertDialog = AlertDialog.Builder(this).create()
        alertDialog.setButton(
            AlertDialog.BUTTON_POSITIVE,
            "Force Crash",
            DialogInterface.OnClickListener { _, _ -> throw IllegalStateException("Test crash") },
        )
        alertDialog.show()
        val button = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE)
        val layoutParams = button.layoutParams as LinearLayout.LayoutParams
        layoutParams.width = ViewGroup.LayoutParams.MATCH_PARENT
        button.layoutParams = layoutParams
    }

    // same display and level filter ("toast level" setting) as the former toast calls of the main activity
    private fun showUserMessage(message: UserMessage) {
        when (message) {
            is UserMessage.Text -> AppToast.toast(message.level, message.text)
            is UserMessage.Resource -> AppToast.toast(message.level, message.resId)
        }
    }

    // ----- the services bound to the AppContainer -----

    override fun onBluetoothIconClick() = onConnectionIconClick()

    override fun reloadSettings() {
        runOnUiThread { settingsLoader.load() }
    }

    override fun handleDarkMode() {
        val mode = container.settingsRepository.themeMode
        themeMode = mode
        uiStyle = container.settingsRepository.uiStyle
        // the night mode is part of the configuration (attachBaseContext): a changed one needs a new activity
        if (mode.forcedNight != appliedNight) recreate()
    }

    override val isExternalStorageWritable: Boolean
        get() = permissions.storageGranted && Environment.MEDIA_MOUNTED == Environment.getExternalStorageState()

    companion object {
        private const val EXTRA_SCREEN = "screen"
        private const val CLEANUP_DELAY_MS = 60_000L
        private const val DETECT_CONNECT_TIMEOUT_MS = 20_000L
        private const val DETECT_CONNECT_POLL_MS = 250L

        /** Opens [screen] on top of the main menu (the activity is `singleTask`: a running one gets it in `onNewIntent`). */
        fun intent(context: Context, screen: Screen): Intent =
            Intent(context, ComposeMainActivity::class.java).putExtra(EXTRA_SCREEN, Screens.id(screen))
    }
}

/** [base] with the night bits of `uiMode` set to [night], the rest of the configuration unset (unchanged). */
private fun nightConfiguration(base: Configuration, night: Boolean): Configuration = Configuration().apply {
    val nightBits = if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    uiMode = (base.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nightBits
}
