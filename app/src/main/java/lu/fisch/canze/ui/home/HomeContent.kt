package lu.fisch.canze.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.data.settings.carFromCode
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.news.News
import lu.fisch.canze.ui.components.OverflowItem
import lu.fisch.canze.ui.main.MainViewModel
import lu.fisch.canze.ui.navigation.CustomTabSelection
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The main menu with its app bar (stateless): [HomeAppBar] above the swipeable tabs. */
@Composable
fun HomeContent(
    @DrawableRes icon: Int,
    connection: ConnectionState,
    menuItems: List<OverflowItem>,
    pages: List<HomePage>,
    pagerState: PagerState,
    news: News?,
    busyPage: Int?,
    onBluetoothClick: () -> Unit,
    onOpen: (HomeButton) -> Unit,
    onLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        HomeAppBar(icon, connection, onBluetoothClick, menuItems)
        HomeScreen(pages, pagerState, news, busyPage, onOpen, onLink, Modifier.weight(1f))
    }
}

/**
 * The main menu of the activity: the tabs are built from the car and the custom buttons (rebuilt
 * when [MainViewModel.refresh] changes) and follow [MainViewModel.page].
 */
@Composable
fun HomeRoute(
    viewModel: MainViewModel,
    menuItems: List<OverflowItem>,
    onBluetoothClick: () -> Unit,
    onOpen: (HomeButton) -> Unit,
    onLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    @Suppress("UNUSED_EXPRESSION")
    viewModel.refresh // the custom buttons and the car may have changed: rebuild the tabs
    val pages = listOf(
        HomeMenu.main(),
        HomeMenu.technical(carFromCode(CanZeApplication.container.appState.car)),
        HomeMenu.experimental(),
        HomeMenu.custom(CustomTabSelection.selectedScreens()),
    )
    val pagerState = rememberPagerState(initialPage = viewModel.page) { pages.size }
    val page = viewModel.page
    LaunchedEffect(page) {
        if (pagerState.currentPage != page) pagerState.animateScrollToPage(page)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { viewModel.showPage(it) }
    }
    val connection by CanZeApplication.container.connectionManager.state.collectAsStateWithLifecycle()
    HomeContent(
        icon = viewModel.icon,
        connection = connection,
        menuItems = menuItems,
        pages = pages,
        pagerState = pagerState,
        news = viewModel.news,
        busyPage = if (viewModel.busy && page < HomePages.CUSTOM) page else null,
        onBluetoothClick = onBluetoothClick,
        onOpen = onOpen,
        onLink = onLink,
        modifier = modifier,
    )
}

@PreviewAll
@Composable
private fun HomeContentPreview() = CanzePreview(showWholeScreen = true) {
    val pages = listOf(HomeMenu.main(), HomeMenu.technical(Car.ZOE_R90))
    HomeContent(
        icon = R.mipmap.ic_launcher,
        connection = ConnectionState.CONNECTED,
        menuItems = listOf(OverflowItem("Settings") {}),
        pages = pages,
        pagerState = rememberPagerState { pages.size },
        news = News("Now ZE50 enabled!", isHtml = false),
        busyPage = null,
        onBluetoothClick = {},
        onOpen = {},
        onLink = {},
    )
}
