package lu.fisch.canze.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import lu.fisch.canze.ui.battery.BatteryRoute
import lu.fisch.canze.ui.braking.BrakingRoute
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.driving.DrivingRoute
import lu.fisch.canze.ui.fieldtest.FieldTestRoute
import lu.fisch.canze.ui.prediction.PredictionRoute
import lu.fisch.canze.ui.settings.CustomButtonsRoute
import lu.fisch.canze.ui.speedcontrol.SpeedcontrolRoute
import lu.fisch.canze.ui.summary.SummaryRoute
import lu.fisch.canze.ui.theme.TokenSheet

/**
 * The Navigation 3 host of [lu.fisch.canze.ui.ComposeMainActivity]. The back stack survives
 * rotation and process death; each entry has its own saved state and ViewModels.
 *
 * [canNavigate] blocks back navigation while driving in safe mode (as the old screens do);
 * [onExit] runs when back is pressed on the first screen.
 */
@Composable
fun CanzeNavigation(
    start: Screen,
    canNavigate: () -> Boolean,
    onExit: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backStack = rememberNavBackStack(start)
    val back: () -> Unit = {
        if (canNavigate()) {
            if (backStack.size > 1) backStack.removeLastOrNull() else onExit()
        }
    }
    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = back,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = { key ->
            NavEntry(key) {
                ScreenContent(key as Screen, onBack = back, onBluetoothClick = onBluetoothClick)
            }
        },
    )
}

/** The composable of each [Screen]. */
@Composable
private fun ScreenContent(screen: Screen, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    when (screen) {
        Screen.Battery -> BatteryRoute(onBack, onBluetoothClick)
        Screen.SettingsCustom -> CustomButtonsRoute(onClose = onBack)
        Screen.ThemeTokens -> ConnectionScaffold(screen.title, onBack, onBluetoothClick) { TokenSheet() }
        Screen.Braking -> BrakingRoute(onBack, onBluetoothClick)
        Screen.Driving -> DrivingRoute(onBack, onBluetoothClick)
        Screen.Speedcontrol -> SpeedcontrolRoute(onBack, onBluetoothClick)
        Screen.Summary -> SummaryRoute(onBack, onBluetoothClick)
        Screen.Prediction -> PredictionRoute(onBack, onBluetoothClick)
        Screen.FieldTest -> FieldTestRoute(onBack, onBluetoothClick)
    }
}
