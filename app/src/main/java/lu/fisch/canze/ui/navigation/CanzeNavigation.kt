package lu.fisch.canze.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import lu.fisch.canze.ui.auxbatt.AuxBattTechRoute
import lu.fisch.canze.ui.battery.BatteryRoute
import lu.fisch.canze.ui.charginggraph.ChargingGraphRoute
import lu.fisch.canze.ui.climatech.ClimaTechRoute
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.LocalWidgetOpener
import lu.fisch.canze.ui.consumption.ConsumptionRoute
import lu.fisch.canze.ui.dash.DashRoute
import lu.fisch.canze.ui.leakcurrents.LeakCurrentsRoute
import lu.fisch.canze.ui.range.RangeRoute
import lu.fisch.canze.ui.settings.CustomButtonsRoute
import lu.fisch.canze.ui.theme.TokenSheet
import lu.fisch.canze.ui.widget.WidgetRoute
import lu.fisch.canze.widgets.Drawable
import lu.fisch.canze.widgets.WidgetView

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
    // a tapped widget opens full screen on top of its screen (Screen.Widget shows the selected drawable)
    val openWidget: (Drawable) -> Unit = { drawable ->
        WidgetView.selectedDrawable = drawable
        backStack.add(Screen.Widget)
    }
    CompositionLocalProvider(LocalWidgetOpener provides openWidget) {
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
}

/** The composable of each [Screen]. */
@Composable
private fun ScreenContent(screen: Screen, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    when (screen) {
        Screen.Battery -> BatteryRoute(onBack, onBluetoothClick)
        Screen.SettingsCustom -> CustomButtonsRoute(onClose = onBack)
        Screen.ThemeTokens -> ConnectionScaffold(screen.title, onBack, onBluetoothClick) { TokenSheet() }
        Screen.ChargingGraph -> ChargingGraphRoute(onBack, onBluetoothClick)
        Screen.LeakCurrents -> LeakCurrentsRoute(onBack, onBluetoothClick)
        Screen.Dash -> DashRoute(onBack, onBluetoothClick)
        Screen.Range -> RangeRoute(onBack, onBluetoothClick)
        Screen.Consumption -> ConsumptionRoute(onBack, onBluetoothClick)
        Screen.ClimaTech -> ClimaTechRoute(onBack, onBluetoothClick)
        Screen.AuxBattTech -> AuxBattTechRoute(onBack, onBluetoothClick)
        Screen.Widget -> WidgetRoute(onBack, onBluetoothClick)
    }
}
