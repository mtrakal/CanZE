package lu.fisch.canze.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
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
 * [onExit] runs when back is pressed on the first screen, on the main menu only when pressed twice
 * ([onExitHint] after the first press, the gesture included). [home] is the content of [Screen.Home],
 * the first screen, which can always be left. [navigator] opens screens from outside of the
 * composition and reports which screen is open above the main menu. [pageContent] replaces the
 * top-level pages other than Home (tests without the application).
 */
@Composable
fun CanzeNavigation(
    start: Screen,
    canNavigate: () -> Boolean,
    onExit: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    onExitHint: () -> Unit = {},
    navigator: ScreenNavigator = remember { ScreenNavigator() },
    home: @Composable () -> Unit = {},
    uiStyle: UiStyle = UiStyle.DEFAULT,
    themeMode: ThemeMode = ThemeMode.DEFAULT,
    pageContent: (@Composable (TopLevel) -> Unit)? = null,
) {
    val backStack = rememberNavBackStack(start)
    val modern = uiStyle == UiStyle.MODERN
    // the modern main menu: pages of the top-level screens
    val pages = rememberTopLevelPages(backStack)
    NavigatorEffects(navigator, backStack, pages, modern)
    // only where the driving screen below would turn into the auto HUD (modern style, phone-class landscape)
    val landscape = showHud(uiStyle)
    val back = menuBack(backStack, pages.takeIf { modern }, landscape, canNavigate, leaveDirectly = start != Screen.Home, onExit, onExitHint)
    // a tapped widget opens full screen on top of its screen (Screen.Widget shows the selected drawable)
    val openWidget: (Drawable) -> Unit = { drawable ->
        SelectedWidget.drawable = drawable
        backStack.add(Screen.Widget)
    }
    // a top-level screen opens as its page in the modern style
    val open: (Screen) -> Unit = { screen ->
        val item = TopLevel.of(screen).takeIf { modern }
        if (item != null) pages.show(item) else backStack.add(screen)
    }
    // the driving screen turned into the auto HUD gets the whole window and keeps its page
    val hud = landscape && pages.pager.currentPage == TopLevel.DRIVING.ordinal
    val homeContent = remember(home) { movableContentOf(home) }
    val menu: @Composable () -> Unit = {
        if (modern) {
            TopLevelPager(pages, swipe = !hud) { item ->
                when {
                    item == TopLevel.HOME -> homeContent()
                    pageContent != null -> pageContent(item)
                    else -> ScreenContent(item.screen, back, open, onBluetoothClick, homeContent, uiStyle, themeMode)
                }
            }
        } else {
            homeContent()
        }
    }
    val display: @Composable () -> Unit = {
        NavDisplay(
            backStack = backStack,
            modifier = modifier,
            onBack = back,
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
            transitionSpec = { fadeThrough() },
            popTransitionSpec = { fadeThrough() },
            entryProvider = { key ->
                NavEntry(key) {
                    ScreenContent(key as Screen, back, open, onBluetoothClick, menu, uiStyle, themeMode)
                }
            },
        )
    }
    // a style switched in the settings moves the screens into or out of the bar scaffold: they keep their state
    val movableDisplay = remember { movableContentOf { content: @Composable () -> Unit -> content() } }
    CompositionLocalProvider(LocalWidgetOpener provides openWidget) {
        if (modern) {
            // the bar is blocked in safe mode like back
            val selected = pages.selected.takeUnless { hud }
            ModernTheme(themeMode) { TopLevelScaffold(selected, onSelect = { if (canNavigate()) pages.show(it) }) { movableDisplay(display) } }
        } else {
            movableDisplay(display)
        }
    }
}

/**
 * The back action (bar arrow, keyboard, system back): [backAction], leaving the main menu only when pressed
 * twice ([onExitHint] after the first press) unless [leaveDirectly]. NavDisplay takes the system back only
 * above the root, so on the menu a handler of its own turns to the home page or leaves.
 */
@Composable
private fun menuBack(
    backStack: NavBackStack<NavKey>,
    pages: TopLevelPages?,
    landscape: Boolean,
    canNavigate: () -> Boolean,
    leaveDirectly: Boolean,
    onExit: () -> Unit,
    onExitHint: () -> Unit,
): () -> Unit {
    val exit = remember { ExitConfirmation() }
    val back = backAction(backStack, pages, landscape, canNavigate) {
        when {
            leaveDirectly -> if (canNavigate()) onExit()
            exit.press() -> onExit()
            else -> onExitHint()
        }
    }
    BackHandler(enabled = backStack.size == 1) { back() }
    return back
}

/** Connects [navigator] with [backStack] and, in the modern style, with the pages of the menu. */
@Composable
private fun NavigatorEffects(navigator: ScreenNavigator, backStack: NavBackStack<NavKey>, pages: TopLevelPages, modern: Boolean) {
    DisposableEffect(backStack, modern) {
        navigator.pageOpener = if (modern) { screen -> TopLevel.of(screen)?.also(pages::show) != null } else null
        navigator.attach(backStack)
        onDispose {
            navigator.pageOpener = null
            navigator.detach()
        }
    }
    // back presses and screens opened inside the composition
    LaunchedEffect(backStack) {
        snapshotFlow { backStack.getOrNull(1) }.collect { navigator.sync() }
    }
    // the shown page counts as the screen above the menu (connection handling of the activity)
    LaunchedEffect(pages, modern) {
        snapshotFlow { pages.pager.settledPage }.collect { page ->
            navigator.page = TopLevel.entries[page].screen.takeIf { modern && it != Screen.Home }
        }
    }
}

/**
 * Back: closes the screen on top (blocked by [canNavigate]), on the menu turns from another page to home
 * ([pages], modern style only), on the home page [onExitMenu].
 */
private fun backAction(
    backStack: MutableList<NavKey>,
    pages: TopLevelPages?,
    landscape: Boolean,
    canNavigate: () -> Boolean,
    onExitMenu: () -> Unit,
): () -> Unit = {
    val onMenu = backStack.size == 1
    val otherPage = onMenu && pages != null && pages.pager.currentPage != TopLevel.HOME.ordinal
    when {
        onMenu && !otherPage -> onExitMenu()
        !canNavigate() -> Unit
        onMenu -> pages?.back()
        else -> repeat(entriesToPop(backStack, landscape)) { backStack.removeLastOrNull() }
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

/**
 * Material "fade through": the old screen fades out quickly, then the new one fades in. The default
 * crossfade of [NavDisplay] (700 ms, both screens drawn with alpha all the time) costs about 40 frames of
 * two whole screens per navigation, too slow on a low-end tablet GPU.
 */
private fun fadeThrough(): ContentTransform =
    fadeIn(tween(FADE_IN_MS, delayMillis = FADE_OUT_MS)) togetherWith fadeOut(tween(FADE_OUT_MS))

private const val FADE_OUT_MS = 90
private const val FADE_IN_MS = 210
