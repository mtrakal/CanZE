package lu.fisch.canze.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import lu.fisch.canze.domain.firmware.FirmwareKind
import lu.fisch.canze.domain.settings.ThemeMode
import lu.fisch.canze.domain.settings.UiStyle
import lu.fisch.canze.ui.alldata.AllDataRoute
import lu.fisch.canze.ui.auxbatt.AuxBattTechRoute
import lu.fisch.canze.ui.battery.BatteryRoute
import lu.fisch.canze.ui.battery.ModernBatteryRoute
import lu.fisch.canze.ui.braking.BrakingRoute
import lu.fisch.canze.ui.braking.ModernBrakingRoute
import lu.fisch.canze.ui.cansee.CanSeeRoute
import lu.fisch.canze.ui.charging.ChargingHistRoute
import lu.fisch.canze.ui.charging.ChargingRoute
import lu.fisch.canze.ui.charging.ChargingTechRoute
import lu.fisch.canze.ui.charging.ModernChargingRoute
import lu.fisch.canze.ui.charginggraph.ChargingGraphRoute
import lu.fisch.canze.ui.climatech.ClimaTechRoute
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.LocalWidgetOpener
import lu.fisch.canze.ui.consumption.ConsumptionRoute
import lu.fisch.canze.ui.consumption.ModernConsumptionRoute
import lu.fisch.canze.ui.dash.DashRoute
import lu.fisch.canze.ui.driving.DrivingHudRoute
import lu.fisch.canze.ui.driving.DrivingRoute
import lu.fisch.canze.ui.driving.ModernDrivingRoute
import lu.fisch.canze.ui.driving.showHud
import lu.fisch.canze.ui.dtc.DtcRoute
import lu.fisch.canze.ui.elmtest.ElmTestRoute
import lu.fisch.canze.ui.fieldtest.FieldTestRoute
import lu.fisch.canze.ui.firmware.FirmwareRoute
import lu.fisch.canze.ui.heatmap.HeatmapBatcompRoute
import lu.fisch.canze.ui.heatmap.HeatmapCellvoltageRoute
import lu.fisch.canze.ui.heatmap.ModernHeatmapBatcompRoute
import lu.fisch.canze.ui.heatmap.ModernHeatmapCellvoltageRoute
import lu.fisch.canze.ui.leakcurrents.LeakCurrentsRoute
import lu.fisch.canze.ui.logging.LoggingRoute
import lu.fisch.canze.ui.prediction.PredictionRoute
import lu.fisch.canze.ui.range.RangeRoute
import lu.fisch.canze.ui.research.ResearchRoute
import lu.fisch.canze.ui.settings.CustomButtonsRoute
import lu.fisch.canze.ui.settings.SettingsRoute
import lu.fisch.canze.ui.speedcontrol.ModernSpeedcontrolRoute
import lu.fisch.canze.ui.speedcontrol.SpeedcontrolRoute
import lu.fisch.canze.ui.summary.SummaryRoute
import lu.fisch.canze.ui.theme.TokenSheet
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.tires.TiresRoute
import lu.fisch.canze.ui.widget.WidgetRoute
import lu.fisch.canze.widgets.Drawable
import lu.fisch.canze.widgets.SelectedWidget

/**
 * The Navigation 3 host of [lu.fisch.canze.ui.ComposeMainActivity]. The back stack survives
 * rotation and process death; each entry has its own saved state and ViewModels.
 *
 * [canNavigate] blocks back navigation while driving in safe mode (as the old screens do);
 * [onExit] runs when back is pressed on the first screen. [home] is the content of [Screen.Home],
 * the first screen, which can always be left. [navigator] opens screens from outside of the
 * composition and reports which screen is open above the main menu.
 */
@Composable
fun CanzeNavigation(
    start: Screen,
    canNavigate: () -> Boolean,
    onExit: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    navigator: ScreenNavigator = remember { ScreenNavigator() },
    home: @Composable () -> Unit = {},
    uiStyle: UiStyle = UiStyle.DEFAULT,
    themeMode: ThemeMode = ThemeMode.DEFAULT,
) {
    val backStack = rememberNavBackStack(start)
    DisposableEffect(backStack) {
        navigator.attach(backStack)
        onDispose { navigator.detach() }
    }
    // back presses and screens opened inside the composition
    LaunchedEffect(backStack) {
        snapshotFlow { backStack.getOrNull(1) }.collect { navigator.sync() }
    }
    // only where the driving screen below would turn into the auto HUD (modern style, phone-class landscape)
    val landscape = showHud(uiStyle)
    val back: () -> Unit = {
        if (backStack.size > 1) {
            if (canNavigate()) repeat(entriesToPop(backStack, landscape)) { backStack.removeLastOrNull() }
        } else if (start == Screen.Home || canNavigate()) {
            onExit()
        }
    }
    // a tapped widget opens full screen on top of its screen (Screen.Widget shows the selected drawable)
    val openWidget: (Drawable) -> Unit = { drawable ->
        SelectedWidget.drawable = drawable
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
                    ScreenContent(
                        key as Screen,
                        onBack = back,
                        onOpen = { screen -> backStack.add(screen) },
                        onBluetoothClick = onBluetoothClick,
                        home = home,
                        uiStyle = uiStyle,
                        themeMode = themeMode,
                    )
                }
            },
        )
    }
}

/** The driving screen in the chosen style; the modern one is wrapped in its own theme and opens the HUD with [onOpenHud]. */
@Composable
private fun DrivingEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit, onOpenHud: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernDrivingRoute(onBack, onBluetoothClick, onOpenHud = onOpenHud) }
    } else {
        DrivingRoute(onBack, onBluetoothClick)
    }
}

/** The driving HUD in the modern style (landscape lock); with the classic style there is no HUD: the classic driving screen. */
@Composable
private fun DrivingHudEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { DrivingHudRoute(onBack, onBluetoothClick, lockLandscape = true) }
    } else {
        DrivingRoute(onBack, onBluetoothClick)
    }
}

/** The battery screen in the chosen style; the modern one opens the heatmaps from its cards with [onOpen]. */
@Composable
private fun BatteryEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit, onOpen: (Screen) -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernBatteryRoute(onBack, onBluetoothClick, onOpen) }
    } else {
        BatteryRoute(onBack, onBluetoothClick)
    }
}

/** The consumption screen in the chosen style. */
@Composable
private fun ConsumptionEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernConsumptionRoute(onBack, onBluetoothClick) }
    } else {
        ConsumptionRoute(onBack, onBluetoothClick)
    }
}

/** The braking screen in the chosen style. */
@Composable
private fun BrakingEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernBrakingRoute(onBack, onBluetoothClick) }
    } else {
        BrakingRoute(onBack, onBluetoothClick)
    }
}

/** The average speed screen in the chosen style. */
@Composable
private fun SpeedcontrolEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernSpeedcontrolRoute(onBack, onBluetoothClick) }
    } else {
        SpeedcontrolRoute(onBack, onBluetoothClick)
    }
}

/** The charging screen in the chosen style. */
@Composable
private fun ChargingEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernChargingRoute(onBack, onBluetoothClick) }
    } else {
        ChargingRoute(onBack, onBluetoothClick)
    }
}

/** The temperature heatmap in the chosen style; the modern one in its own theme. */
@Composable
private fun HeatmapBatcompEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernHeatmapBatcompRoute(onBack, onBluetoothClick) }
    } else {
        HeatmapBatcompRoute(onBack, onBluetoothClick)
    }
}

/** The voltage heatmap in the chosen style; the modern one (cell card on tap) in its own theme. */
@Composable
private fun HeatmapCellvoltageEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernHeatmapCellvoltageRoute(onBack, onBluetoothClick) }
    } else {
        HeatmapCellvoltageRoute(onBack, onBluetoothClick)
    }
}

/** The composable of each [Screen]; [onOpen] puts another screen on top. */
@Composable
private fun ScreenContent(
    screen: Screen,
    onBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    onBluetoothClick: () -> Unit,
    home: @Composable () -> Unit,
    uiStyle: UiStyle,
    themeMode: ThemeMode,
) {
    when (screen) {
        Screen.Home -> home()
        Screen.Battery -> BatteryEntry(uiStyle, themeMode, onBack, onBluetoothClick, onOpen)
        Screen.Settings -> SettingsRoute(onClose = onBack, onOpen = onOpen)
        Screen.SettingsCustom -> CustomButtonsRoute(onClose = onBack)
        Screen.ThemeTokens -> ConnectionScaffold(screen.title, onBack, onBluetoothClick) { TokenSheet() }
        Screen.ChargingTech -> ChargingTechRoute(onBack, onBluetoothClick)
        Screen.ChargingHist -> ChargingHistRoute(onBack, onBluetoothClick)
        Screen.HeatmapBatcomp -> HeatmapBatcompEntry(uiStyle, themeMode, onBack, onBluetoothClick)
        Screen.HeatmapCellvoltage -> HeatmapCellvoltageEntry(uiStyle, themeMode, onBack, onBluetoothClick)
        Screen.Charging -> ChargingEntry(uiStyle, themeMode, onBack, onBluetoothClick)
        Screen.Firmware -> FirmwareRoute(screen, FirmwareKind.FIRMWARE, onBack, onBluetoothClick)
        Screen.TwingoTest -> FirmwareRoute(screen, FirmwareKind.TWINGO, onBack, onBluetoothClick)
        Screen.TwizyTest -> FirmwareRoute(screen, FirmwareKind.TWIZY, onBack, onBluetoothClick)
        Screen.Research -> ResearchRoute(onBack, onBluetoothClick)
        Screen.Tires -> TiresRoute(onBack, onBluetoothClick)
        Screen.Braking -> BrakingEntry(uiStyle, themeMode, onBack, onBluetoothClick)
        Screen.Driving -> DrivingEntry(uiStyle, themeMode, onBack, onBluetoothClick, onOpenHud = { onOpen(Screen.DrivingHud) })
        Screen.DrivingHud -> DrivingHudEntry(uiStyle, themeMode, onBack, onBluetoothClick)
        Screen.Speedcontrol -> SpeedcontrolEntry(uiStyle, themeMode, onBack, onBluetoothClick)
        Screen.Summary -> SummaryRoute(onBack, onBluetoothClick)
        Screen.Prediction -> PredictionRoute(onBack, onBluetoothClick)
        Screen.FieldTest -> FieldTestRoute(onBack, onBluetoothClick)
        Screen.Dtc -> DtcRoute(onBack, onBluetoothClick)
        Screen.AllData -> AllDataRoute(onBack, onBluetoothClick)
        Screen.ElmTest -> ElmTestRoute(onBack, onBluetoothClick)
        Screen.CanSee -> CanSeeRoute(onClose = onBack)
        Screen.Logging -> LoggingRoute(onClose = onBack)
        Screen.ChargingGraph -> ChargingGraphRoute(onBack, onBluetoothClick)
        Screen.LeakCurrents -> LeakCurrentsRoute(onBack, onBluetoothClick)
        Screen.Dash -> DashRoute(onBack, onBluetoothClick)
        Screen.Range -> RangeRoute(onBack, onBluetoothClick)
        Screen.Consumption -> ConsumptionEntry(uiStyle, themeMode, onBack, onBluetoothClick)
        Screen.ClimaTech -> ClimaTechRoute(onBack, onBluetoothClick)
        Screen.AuxBattTech -> AuxBattTechRoute(onBack, onBluetoothClick)
        Screen.Widget -> WidgetRoute(onBack, onBluetoothClick)
    }
}
