package lu.fisch.canze.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.activities.SystemUiCompat
import lu.fisch.canze.androidauto.CanZeCarScreen
import lu.fisch.canze.classes.SafeDriving
import lu.fisch.canze.ui.components.PollerHaltedHost
import lu.fisch.canze.ui.navigation.CanzeNavigation
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.navigation.Screens
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.widgets.WidgetHost

/**
 * The single activity of the Compose screens. Until the main menu is converted (4.5) it is
 * started from the old menu for one screen ([intent]) and finishes when back leaves that screen.
 *
 * Connection handling as `CanzeActivity`: connect when a screen opens, disconnect when the app
 * goes to the background (unless Bluetooth background mode or Android Auto keep it), reconnect
 * when it comes back. The fields a screen needs are polled while its flows are collected.
 */
class ComposeMainActivity :
    AppCompatActivity(),
    WidgetHost,
    PollerHaltedHost {
    private val connection get() = CanZeApplication.container.connectionManager

    /** Back left the activity (not the home button or another app). */
    private var back = false

    /** The activity disconnected itself in onPause and reconnects in onResume. */
    private var leftOnItsOwn = false

    /** A widget was opened full screen: keep the connection (as `CanzeActivity`). */
    override var widgetClicked: Boolean = false

    /** Settings screens leave the connection alone (Settings stopped it). */
    private var handlesConnection = true

    /** A screen halted the poller (firmware): keep the connection as it is on pause. */
    override var pollerHalted: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val start = Screens.byId(intent.getStringExtra(EXTRA_SCREEN))
        if (start == null) {
            finish()
            return
        }
        SystemUiCompat.applySafeSystemBars(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // the old widgets resolve theme colours with the theme of the screen on top
        CanZeApplication.container.activeTheme?.localTheme = theme
        handlesConnection = start.needsConnection
        if (handlesConnection) connection.ensureConnected()

        setContent {
            CanzeTheme {
                CanzeNavigation(
                    start = start,
                    canNavigate = { SafeDriving.isSafe }, // no navigation while driving in safe mode
                    onExit = {
                        back = true
                        finish()
                    },
                    onBluetoothClick = { CanZeApplication.container.bluetoothIconHandler?.onBluetoothIconClick() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        CanZeApplication.container.activeTheme?.localTheme = theme
        if (handlesConnection && leftOnItsOwn && !widgetClicked) {
            Thread { connection.connect() }.start()
            leftOnItsOwn = false
        }
        widgetClicked = false
    }

    override fun onPause() {
        super.onPause()
        // stop here if the screen has halted the poller (`CanzeActivity.doReStartQueueOnResume`)
        if (pollerHalted) return
        // stop here if the connection should stay up (also while Android Auto shows CanZE)
        if (!handlesConnection || CanZeApplication.container.appState.bluetoothBackgroundMode || CanZeCarScreen.isActive) return
        if (!back && !isFinishing && !widgetClicked) connection.disconnect(reset = false)
        if (!widgetClicked) leftOnItsOwn = true
    }

    override fun onDestroy() {
        // leaving the screens: the main menu polls only the application fields again
        if (handlesConnection && isFinishing) CanZeApplication.container.device?.clearFields()
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_SCREEN = "screen"

        fun intent(context: Context, screen: Screen): Intent =
            Intent(context, ComposeMainActivity::class.java).putExtra(EXTRA_SCREEN, Screens.id(screen))
    }
}
