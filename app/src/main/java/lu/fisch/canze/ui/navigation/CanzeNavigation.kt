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
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import lu.fisch.canze.domain.settings.ThemeMode
import lu.fisch.canze.domain.settings.UiStyle
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.LocalWidgetOpener
import lu.fisch.canze.ui.driving.showHud
import lu.fisch.canze.ui.theme.TokenSheet
import lu.fisch.canze.ui.theme.modern.ModernTheme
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
    // the bar of the modern style: a tap replaces the stack above home, like back it is blocked in safe mode
    val select: (TopLevel) -> Unit = { item ->
        if (TopLevel.of(backStack) != item && canNavigate()) backStack.showTopLevel(item)
    }
    // the driving screen turned into the auto HUD gets the whole window
    val selected = TopLevel.of(backStack).takeUnless { landscape && it == TopLevel.DRIVING }
    val display: @Composable () -> Unit = {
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
    CompositionLocalProvider(LocalWidgetOpener provides openWidget) {
        if (uiStyle == UiStyle.MODERN) {
            ModernTheme(themeMode) { TopLevelScaffold(selected, select, content = display) }
        } else {
            display()
        }
    }
}

/** Shows [item] as [TopLevel.backStack]: keeps a home root (and its state), replaces everything else. */
fun MutableList<NavKey>.showTopLevel(item: TopLevel) {
    if (firstOrNull() == Screen.Home) {
        while (size > 1) removeAt(lastIndex)
        if (item != TopLevel.HOME) add(item.screen)
    } else {
        clear()
        addAll(item.backStack)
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
        Screen.ThemeTokens -> ConnectionScaffold(screen.title, onBack, onBluetoothClick) { TokenSheet() }
        Screen.Driving -> DrivingEntry(uiStyle, themeMode, onBack, onBluetoothClick, onOpenHud = { onOpen(Screen.DrivingHud) })
        Screen.DrivingHud -> DrivingHudEntry(uiStyle, themeMode, onBack, onBluetoothClick)
        Screen.Widget -> WidgetRoute(onBack, onBluetoothClick)
        else -> StyledScreen(screen, uiStyle, themeMode, onBack, onBluetoothClick, onOpen)
    }
}
