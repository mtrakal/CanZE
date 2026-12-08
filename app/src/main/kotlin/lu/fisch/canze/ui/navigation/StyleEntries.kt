package lu.fisch.canze.ui.navigation

import androidx.compose.runtime.Composable
import lu.fisch.canze.domain.settings.ThemeMode
import lu.fisch.canze.domain.settings.UiStyle
import lu.fisch.canze.ui.battery.BatteryRoute
import lu.fisch.canze.ui.battery.ModernBatteryRoute
import lu.fisch.canze.ui.driving.DrivingHudRoute
import lu.fisch.canze.ui.driving.DrivingRoute
import lu.fisch.canze.ui.driving.ModernDrivingRoute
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

/** A screen in the chosen style: [modern] in its own theme, or [classic]. */
@Composable
internal fun StyledEntry(uiStyle: UiStyle, themeMode: ThemeMode, classic: @Composable () -> Unit, modern: @Composable () -> Unit) {
    if (uiStyle == UiStyle.MODERN) {
        ModernTheme(themeMode) { modern() }
    } else {
        classic()
    }
}
