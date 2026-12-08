package lu.fisch.canze.ui.driving

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.StateFlow
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.settings.UiStyle

/**
 * Whether the modern driving screen shows the HUD instead of its portrait layout: only in landscape,
 * only in the modern style and only on a window of compact height (a phone; tablets keep the cards).
 * The classic driving screen never switches.
 */
fun showHud(landscape: Boolean, uiStyle: UiStyle, heightDp: Int): Boolean =
    landscape && uiStyle == UiStyle.MODERN && heightDp < COMPACT_HEIGHT_DP

/** [showHud] for the current window: its orientation and its height (the window, not the whole screen). */
@Composable
fun showHud(uiStyle: UiStyle): Boolean {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val heightDp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp().value.toInt() }
    return showHud(landscape, uiStyle, heightDp)
}

/** Window heights below this are phone-class (Material compact height). */
private const val COMPACT_HEIGHT_DP = 480

/** The driving HUD opened as its own screen: collects the [viewModel] and shows [DrivingHudContent]. */
@Composable
fun DrivingHudRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    lockLandscape: Boolean,
    modifier: Modifier = Modifier,
    viewModel: DrivingViewModel = viewModel {
        val container = CanZeApplication.container
        DrivingViewModel(container.observeDriving, container.settingsRepository, container.milesMode())
    },
    connectionState: StateFlow<ConnectionState> = CanZeApplication.container.connectionManager.state,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val eco by viewModel.eco.collectAsStateWithLifecycle()
    val mirrored by viewModel.hudMirror.collectAsStateWithLifecycle()
    val connection by connectionState.collectAsStateWithLifecycle()
    DrivingHudContent(
        state = state,
        eco = eco,
        mirrored = mirrored,
        onMirrorChange = { viewModel.onIntent(DrivingIntent.SetHudMirror(it)) },
        lockLandscape = lockLandscape,
        onBack = onBack,
        onBluetoothClick = onBluetoothClick,
        modifier = modifier,
        connection = connection,
        onIntent = viewModel::onIntent,
    )
}

/**
 * The HUD with its window effects: max brightness while the [mirrored] is on, and the landscape lock
 * while [lockLandscape] (an explicitly opened HUD; the auto switch of the modern driving screen passes
 * false: the user turned the phone on purpose, so turning back returns to the portrait screen). Both
 * are restored when the mirror goes off or the content leaves. The keep-screen-on flag is not set
 * here: the activity keeps the screen on for every screen above its main menu.
 */
@Composable
fun DrivingHudContent(
    state: DrivingState,
    eco: DrivingEco,
    mirrored: Boolean,
    onMirrorChange: (Boolean) -> Unit,
    lockLandscape: Boolean,
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    connection: ConnectionState = ConnectionState.CONNECTED,
    onIntent: (DrivingIntent) -> Unit = {},
) {
    HudWindow(LocalActivity.current, mirrored, lockLandscape)
    if (state.distanceDialog) {
        DistanceDialog(onIntent = onIntent)
    }
    DrivingHudScreen(
        state = state,
        eco = eco,
        mirrored = mirrored,
        onMirrorChange = onMirrorChange,
        onBack = onBack,
        onBluetoothClick = onBluetoothClick,
        modifier = modifier,
        connection = connection,
    )
}

/**
 * Max brightness while the mirror is on, and the landscape lock while [lockLandscape]; both are
 * restored when the mirror goes off or the content leaves. Without an activity (previews) nothing happens.
 */
@Composable
private fun HudWindow(activity: Activity?, mirrored: Boolean, lockLandscape: Boolean) {
    DisposableEffect(activity, mirrored) {
        val previous = activity?.window?.attributes?.screenBrightness
        if (mirrored) activity?.setScreenBrightness(MAX_BRIGHTNESS)
        onDispose { if (mirrored && previous != null) activity.setScreenBrightness(previous) }
    }
    DisposableEffect(activity, lockLandscape) {
        val previous = activity?.requestedOrientation
        if (lockLandscape) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            if (lockLandscape && previous != null) activity.requestedOrientation = previous
        }
    }
}

private fun Activity.setScreenBrightness(value: Float) {
    window.attributes = window.attributes.apply { screenBrightness = value }
}

/** The screen brightness of the mirror: the full value of the window. */
private const val MAX_BRIGHTNESS = 1f
