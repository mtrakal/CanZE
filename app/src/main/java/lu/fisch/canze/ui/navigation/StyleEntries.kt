package lu.fisch.canze.ui.navigation

import androidx.compose.runtime.Composable
import lu.fisch.canze.domain.settings.ThemeMode
import lu.fisch.canze.domain.settings.UiStyle
import lu.fisch.canze.ui.auxbatt.AuxBattTechRoute
import lu.fisch.canze.ui.auxbatt.ModernAuxBattTechRoute
import lu.fisch.canze.ui.battery.BatteryRoute
import lu.fisch.canze.ui.battery.ModernBatteryRoute
import lu.fisch.canze.ui.braking.BrakingRoute
import lu.fisch.canze.ui.braking.ModernBrakingRoute
import lu.fisch.canze.ui.charging.ChargingRoute
import lu.fisch.canze.ui.charging.ModernChargingRoute
import lu.fisch.canze.ui.consumption.ConsumptionRoute
import lu.fisch.canze.ui.consumption.ModernConsumptionRoute
import lu.fisch.canze.ui.driving.DrivingHudRoute
import lu.fisch.canze.ui.driving.DrivingRoute
import lu.fisch.canze.ui.driving.ModernDrivingRoute
import lu.fisch.canze.ui.heatmap.HeatmapBatcompRoute
import lu.fisch.canze.ui.heatmap.HeatmapCellvoltageRoute
import lu.fisch.canze.ui.heatmap.ModernHeatmapBatcompRoute
import lu.fisch.canze.ui.heatmap.ModernHeatmapCellvoltageRoute
import lu.fisch.canze.ui.range.ModernRangeRoute
import lu.fisch.canze.ui.range.RangeRoute
import lu.fisch.canze.ui.speedcontrol.ModernSpeedcontrolRoute
import lu.fisch.canze.ui.speedcontrol.SpeedcontrolRoute
import lu.fisch.canze.ui.theme.modern.ModernTheme

/* Each screen with a modern version in the chosen UI style ([CanzeNavigation]); the modern one in its own theme. */

/** The driving screen in the chosen style; the modern one is wrapped in its own theme and opens the HUD with [onOpenHud]. */
@Composable
internal fun DrivingEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit, onOpenHud: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernDrivingRoute(onBack, onBluetoothClick, onOpenHud = onOpenHud) }
    } else {
        DrivingRoute(onBack, onBluetoothClick)
    }
}

/** The driving HUD in the modern style (landscape lock); with the classic style there is no HUD: the classic driving screen. */
@Composable
internal fun DrivingHudEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { DrivingHudRoute(onBack, onBluetoothClick, lockLandscape = true) }
    } else {
        DrivingRoute(onBack, onBluetoothClick)
    }
}

/** The battery screen in the chosen style; the modern one opens the heatmaps from its cards with [onOpen]. */
@Composable
internal fun BatteryEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit, onOpen: (Screen) -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernBatteryRoute(onBack, onBluetoothClick, onOpen) }
    } else {
        BatteryRoute(onBack, onBluetoothClick)
    }
}

/** The consumption screen in the chosen style. */
@Composable
internal fun ConsumptionEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernConsumptionRoute(onBack, onBluetoothClick) }
    } else {
        ConsumptionRoute(onBack, onBluetoothClick)
    }
}

/** The braking screen in the chosen style. */
@Composable
internal fun BrakingEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernBrakingRoute(onBack, onBluetoothClick) }
    } else {
        BrakingRoute(onBack, onBluetoothClick)
    }
}

/** The average speed screen in the chosen style. */
@Composable
internal fun SpeedcontrolEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernSpeedcontrolRoute(onBack, onBluetoothClick) }
    } else {
        SpeedcontrolRoute(onBack, onBluetoothClick)
    }
}

/** The range screen in the chosen style. */
@Composable
internal fun RangeEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernRangeRoute(onBack, onBluetoothClick) }
    } else {
        RangeRoute(onBack, onBluetoothClick)
    }
}

/** The charging screen in the chosen style. */
@Composable
internal fun ChargingEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernChargingRoute(onBack, onBluetoothClick) }
    } else {
        ChargingRoute(onBack, onBluetoothClick)
    }
}

/** The temperature heatmap in the chosen style; the modern one in its own theme. */
@Composable
internal fun HeatmapBatcompEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernHeatmapBatcompRoute(onBack, onBluetoothClick) }
    } else {
        HeatmapBatcompRoute(onBack, onBluetoothClick)
    }
}

/** The voltage heatmap in the chosen style; the modern one (cell card on tap) in its own theme. */
@Composable
internal fun HeatmapCellvoltageEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernHeatmapCellvoltageRoute(onBack, onBluetoothClick) }
    } else {
        HeatmapCellvoltageRoute(onBack, onBluetoothClick)
    }
}

/** The 12 V battery screen in the chosen style. */
@Composable
internal fun AuxBattTechEntry(uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { ModernAuxBattTechRoute(onBack, onBluetoothClick) }
    } else {
        AuxBattTechRoute(onBack, onBluetoothClick)
    }
}
