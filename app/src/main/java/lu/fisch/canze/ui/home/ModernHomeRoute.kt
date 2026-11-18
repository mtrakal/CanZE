package lu.fisch.canze.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.data.settings.carFromCode
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.home.HomeGroup
import lu.fisch.canze.ui.components.OverflowItem
import lu.fisch.canze.ui.main.MainViewModel
import lu.fisch.canze.ui.navigation.CatalogScreen
import lu.fisch.canze.ui.navigation.CustomTabSelection
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.navigation.ScreenCatalog
import lu.fisch.canze.ui.settings.SettingsViewModel
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * The modern home screen with its data: the status card from [HomeStatusViewModel], the tiles of the
 * screens the car has (no tires on a ZOE phase 2, as the classic technical tab), the custom buttons
 * as quick access. A group with one screen opens it, the others open [GroupSheet]; [onOpen] opens a
 * screen (the caller checks the safe driving mode and the dongle, as for the classic buttons).
 */
@Composable
fun ModernHomeRoute(
    viewModel: MainViewModel,
    menuItems: List<OverflowItem>,
    onBluetoothClick: () -> Unit,
    onOpen: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    statusViewModel: HomeStatusViewModel = viewModel { HomeStatusViewModel(CanZeApplication.container.observeHomeStatus) },
) {
    @Suppress("UNUSED_EXPRESSION")
    viewModel.refresh // the custom buttons and the car may have changed
    val container = CanZeApplication.container
    val status by statusViewModel.state.collectAsStateWithLifecycle()
    val connection by container.connectionManager.state.collectAsStateWithLifecycle()
    val car = container.appState.car
    val groups = homeGroups(ScreenCatalog.all.filter { it.key != ScreenCatalog.TIRES || carFromCode(car) != Car.ZOE_PH2 })
    var openGroup by rememberSaveable { mutableStateOf<String?>(null) }
    ModernHomeScreen(
        carName = SettingsViewModel.CAR_MODELS.firstOrNull { it.value == car.toString() }?.label.orEmpty(),
        connection = connection,
        status = status,
        groups = groups,
        quick = CustomTabSelection.selectedScreens(),
        news = viewModel.news?.text?.takeUnless { viewModel.news?.isHtml == true },
        menuItems = menuItems,
        onBluetoothClick = onBluetoothClick,
        onGroup = { group ->
            val screens = groups.firstOrNull { it.first == group }?.second.orEmpty()
            if (screens.size == 1) onOpen(screens.first().screen) else openGroup = group.key
        },
        onQuick = { onOpen(it.screen) },
        modifier = modifier,
    )
    val sheet = groups.firstOrNull { it.first.key == openGroup }
    if (sheet != null) {
        GroupSheet(sheet.first, sheet.second, onDismiss = { openGroup = null }) { screen ->
            openGroup = null
            onOpen(screen.screen)
        }
    }
}

/** The screens of [group] in a bottom sheet: icon and name; a tap opens the screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupSheet(group: HomeGroup, screens: List<CatalogScreen>, onDismiss: () -> Unit, onPick: (CatalogScreen) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        GroupList(group, screens, onPick)
    }
}

/** The title of [group] and a row per screen (the content of [GroupSheet]). */
@Composable
internal fun GroupList(group: HomeGroup, screens: List<CatalogScreen>, onPick: (CatalogScreen) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.padding(bottom = SHEET_BOTTOM)) {
        Text(
            stringResource(group.titleRes),
            Modifier.padding(horizontal = SHEET_PADDING, vertical = ROW_PADDING),
            style = ModernTheme.type.title,
            color = scheme.onSurface,
        )
        screens.forEach { screen ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onPick(screen) }
                    .padding(horizontal = SHEET_PADDING, vertical = ROW_PADDING),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(screen.icon), contentDescription = null, modifier = Modifier.size(ICON), tint = scheme.onSurfaceVariant)
                Text(stringResource(screen.title), Modifier.padding(start = SHEET_PADDING), style = ModernTheme.type.body, color = scheme.onSurface)
            }
        }
    }
}

private val SHEET_PADDING = 24.dp
private val ROW_PADDING = 12.dp
private val SHEET_BOTTOM = 16.dp
private val ICON = 32.dp

@PreviewAll
@Composable
private fun GroupListPreview() = CanzePreview {
    ModernTheme {
        GroupList(HomeGroup.CHARGING, homeGroups(ScreenCatalog.all).first { it.first == HomeGroup.CHARGING }.second, onPick = {})
    }
}
