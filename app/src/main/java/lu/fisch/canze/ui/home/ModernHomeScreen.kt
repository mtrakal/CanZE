package lu.fisch.canze.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.home.HomeGroup
import lu.fisch.canze.ui.components.BluetoothStateIcon
import lu.fisch.canze.ui.components.OverflowItem
import lu.fisch.canze.ui.components.OverflowMenu
import lu.fisch.canze.ui.navigation.CatalogScreen
import lu.fisch.canze.ui.navigation.ScreenCatalog
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * The modern home screen (canvas export 2, plan 2): the app bar, the status card of the car, the
 * eight group tiles (two columns, four on a wide window), the quick access chips (the custom
 * buttons) and the news line. [groups] are the tiles the car has, each with its screens.
 */
@Composable
fun ModernHomeScreen(
    carName: String,
    connection: ConnectionState,
    status: HomeStatusState,
    groups: List<Pair<HomeGroup, List<CatalogScreen>>>,
    quick: List<CatalogScreen>,
    news: String?,
    menuItems: List<OverflowItem>,
    onBluetoothClick: () -> Unit,
    onGroup: (HomeGroup) -> Unit,
    onQuick: (CatalogScreen) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().background(scheme.surface)) {
        Row(Modifier.fillMaxWidth().height(APP_BAR), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(ModernTheme.space.screenPadding))
            Image(painterResource(R.mipmap.ic_launcher), contentDescription = null, modifier = Modifier.size(LOGO))
            Text(
                stringResource(R.string.app_name),
                Modifier.weight(1f).padding(start = GAP),
                style = ModernTheme.type.title,
                color = scheme.onSurface,
                maxLines = 1,
            )
            BluetoothStateIcon(connection, onBluetoothClick)
            OverflowMenu(menuItems, tint = scheme.onSurface)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val columns = if (maxWidth >= WIDE) WIDE_COLUMNS else COLUMNS
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ModernTheme.space.screenPadding, vertical = GAP),
                verticalArrangement = Arrangement.spacedBy(TILE_GAP),
            ) {
                StatusCard(carName, status)
                groups.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                        row.forEach { (group, screens) -> GroupTile(group, screens, { onGroup(group) }, Modifier.weight(1f)) }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                if (quick.isNotEmpty()) QuickAccess(quick, onQuick)
                if (!news.isNullOrEmpty()) Text(news, style = ModernTheme.type.label, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** The car, its usable state of charge with a bar, the range, and SOH, 12 V and the plug. */
@Composable
private fun StatusCard(carName: String, status: HomeStatusState) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    val content = scheme.onPrimaryContainer
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ModernShapeTokens.hero)
            .background(scheme.primaryContainer)
            .padding(STATUS_PADDING),
    ) {
        Text(carName, style = type.cardTitle, color = content, maxLines = 1)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(status.userSoc, style = type.heroValue, color = content, maxLines = 1)
            Text("%", Modifier.padding(start = UNIT_GAP, bottom = UNIT_BOTTOM), style = type.cardTitle, color = content)
            Spacer(Modifier.weight(1f))
            Text(status.range, style = type.valueKw, color = content, maxLines = 1)
            Text(stringResource(R.string.unit_Km).trim(), Modifier.padding(start = UNIT_GAP, bottom = UNIT_BOTTOM), style = type.cardTitle, color = content)
        }
        LinearProgressIndicator(
            progress = { status.socFraction },
            modifier = Modifier.fillMaxWidth().padding(vertical = GAP).clip(ModernShapeTokens.full),
            color = scheme.primary,
            trackColor = scheme.surfaceContainerHighest,
            drawStopIndicator = {},
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            StatusValue(stringResource(R.string.home_health), "${status.stateOfHealth} %")
            StatusValue("12 V", "${status.auxVoltage} V")
            StatusValue(
                stringResource(R.string.label_Plug),
                when (status.plugged) {
                    true -> stringResource(R.string.home_plugged)
                    false -> stringResource(R.string.home_unplugged)
                    null -> HomeStatusState.DASH
                },
            )
        }
    }
}

@Composable
private fun StatusValue(label: String, value: String) {
    val content = MaterialTheme.colorScheme.onPrimaryContainer
    Column {
        Text(label, style = ModernTheme.type.label, color = content, maxLines = 1)
        Text(value, style = ModernTheme.type.cardTitle, color = content, maxLines = 1)
    }
}

/** A group: its icon in a circle, its title and the names of its first screens. */
@Composable
private fun GroupTile(group: HomeGroup, screens: List<CatalogScreen>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val names = screens.map { stringResource(it.title) }
    Column(
        modifier
            .height(TILE_HEIGHT)
            .clip(ModernShapeTokens.tile)
            .background(scheme.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(TILE_PADDING),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(Modifier.size(ICON_CIRCLE).clip(CircleShape).background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
            screens.firstOrNull()?.let { screen ->
                Icon(painterResource(screen.icon), contentDescription = null, modifier = Modifier.size(ICON), tint = scheme.onPrimaryContainer)
            }
        }
        Column {
            Text(stringResource(group.titleRes), style = ModernTheme.type.body, color = scheme.onSurface, maxLines = 1)
            Text(names.joinToString(" · "), style = ModernTheme.type.label, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** "Quick access" and the custom buttons as chips in one scrolling row. */
@Composable
private fun QuickAccess(quick: List<CatalogScreen>, onQuick: (CatalogScreen) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
        Text(stringResource(R.string.home_quick_access).uppercase(), style = ModernTheme.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            quick.forEach { screen ->
                AssistChip(
                    onClick = { onQuick(screen) },
                    label = { Text(stringResource(screen.title), maxLines = 1) },
                    leadingIcon = { Icon(painterResource(screen.icon), contentDescription = null, modifier = Modifier.size(CHIP_ICON)) },
                    modifier = Modifier.height(CHIP_HEIGHT),
                )
            }
        }
    }
}

/** The tile title of a group. */
@get:StringRes
internal val HomeGroup.titleRes: Int
    get() = when (this) {
        HomeGroup.DRIVING -> R.string.button_Driving
        HomeGroup.BATTERY -> R.string.button_Battery
        HomeGroup.CHARGING -> R.string.button_Charging
        HomeGroup.RANGE -> R.string.button_Range
        HomeGroup.CLIMATE -> R.string.button_Climate
        HomeGroup.TIRES -> R.string.button_Tires
        HomeGroup.DIAGNOSTICS -> R.string.home_group_diagnostics
        HomeGroup.EXPERT -> R.string.home_group_expert
    }

/** The groups with the catalog screens of [available], groups without any left out. */
fun homeGroups(available: List<CatalogScreen>): List<Pair<HomeGroup, List<CatalogScreen>>> = HomeGroup.entries.mapNotNull { group ->
    group.screenKeys.mapNotNull { key -> available.firstOrNull { it.key == key } }.takeIf { it.isNotEmpty() }?.let { group to it }
}

private const val COLUMNS = 2
private const val WIDE_COLUMNS = 4
private val WIDE = 600.dp
private val APP_BAR = 56.dp
private val LOGO = 32.dp
private val GAP = 8.dp
private val TILE_GAP = 10.dp
private val TILE_HEIGHT = 104.dp
private val TILE_PADDING = 12.dp
private val ICON_CIRCLE = 40.dp
private val ICON = 28.dp
private val STATUS_PADDING = 16.dp
private val UNIT_GAP = 4.dp
private val UNIT_BOTTOM = 8.dp
private val CHIP_HEIGHT = 48.dp
private val CHIP_ICON = 18.dp

@PreviewAll
@Composable
private fun ModernHomeScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernHomeScreen(
            carName = "ZOE Ph2 (ZE50)",
            connection = ConnectionState.CONNECTED,
            status = HomeStatusState("64", 0.64f, "214", "91", "14.1", plugged = false),
            groups = homeGroups(ScreenCatalog.all),
            quick = ScreenCatalog.all.take(3),
            news = "Now ZE50 enabled!",
            menuItems = emptyList(),
            onBluetoothClick = {},
            onGroup = {},
            onQuick = {},
        )
    }
}
