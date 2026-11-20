package lu.fisch.canze.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * A screen with today's app bar (`CanzeActivity` + `menu_empty`): back arrow, title, Bluetooth
 * state icon. The icon follows `ConnectionManager.state`; tapping it reconnects
 * ([onBluetoothClick]).
 */
@Composable
fun ConnectionScaffold(
    @StringRes title: Int,
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    connectionState: StateFlow<ConnectionState> = CanZeApplication.container.connectionManager.state,
    actions: @Composable RowScope.() -> Unit = {},
    containerColor: Color = CanzeTheme.colors.background,
    appBarColor: Color = CanzeTheme.colors.appBar,
    onAppBarColor: Color = CanzeTheme.colors.onAppBar,
    content: @Composable () -> Unit,
) {
    val state by connectionState.collectAsStateWithLifecycle()
    ConnectionScaffold(
        title = stringResource(title),
        connection = state,
        onBack = onBack,
        onBluetoothClick = onBluetoothClick,
        modifier = modifier,
        actions = actions,
        containerColor = containerColor,
        appBarColor = appBarColor,
        onAppBarColor = onAppBarColor,
        content = content,
    )
}

/** Stateless variant (previews, screenshot tests). */
@Composable
fun ConnectionScaffold(
    title: String,
    connection: ConnectionState,
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    containerColor: Color = CanzeTheme.colors.background,
    appBarColor: Color = CanzeTheme.colors.appBar,
    onAppBarColor: Color = CanzeTheme.colors.onAppBar,
    content: @Composable () -> Unit,
) {
    Column(modifier.fillMaxSize().background(containerColor)) {
        CanzeAppBar(title, connection, onBack, onBluetoothClick, actions, appBarColor, onAppBarColor)
        Box(Modifier.fillMaxWidth().weight(1f)) { content() }
    }
}

/**
 * False where the screen is shown beside the list it was opened from (plan 4, AD.5): the app bar has
 * no back arrow, the title starts like without one.
 */
val LocalUpArrow = staticCompositionLocalOf { true }

/** `Widget.AppCompat.ActionBar`: 56dp, app bar colour, 4dp shadow; title 72dp from the start. */
@Composable
private fun CanzeAppBar(
    title: String,
    connection: ConnectionState,
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    appBarColor: Color,
    onAppBarColor: Color,
) {
    val dimens = CanzeTheme.dimens
    Surface(color = appBarColor, contentColor = onAppBarColor, shadowElevation = dimens.appBarElevation) {
        Row(Modifier.fillMaxWidth().height(dimens.appBarHeight), verticalAlignment = Alignment.CenterVertically) {
            val up = LocalUpArrow.current
            if (up) {
                IconTooltip(stringResource(R.string.navigate_up)) {
                    Box(
                        Modifier.size(dimens.appBarHeight).clickable(role = Role.Button, onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.navigate_up),
                            tint = onAppBarColor,
                        )
                    }
                }
            }
            Text(
                title,
                Modifier.weight(1f).padding(start = if (up) dimens.appBarTitleStart - dimens.appBarHeight else dimens.appBarContentInset),
                style = CanzeTheme.text.appBarTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BluetoothStateIcon(connection, onBluetoothClick)
            actions()
        }
    }
}

/** `animated_menu_item`: 24dp icon with 16dp padding, animated while connecting. */
@Composable
internal fun BluetoothStateIcon(connection: ConnectionState, onClick: () -> Unit) {
    val frame = when (connection) {
        ConnectionState.DISCONNECTED -> R.drawable.bluetooth_none

        ConnectionState.CONNECTED -> R.drawable.bluetooth_3

        ConnectionState.CONNECTING -> {
            // animation_bluetooth: 0 1 2 3 2 1, 200 ms each
            var index by remember { mutableIntStateOf(0) }
            LaunchedEffect(Unit) {
                while (true) {
                    delay(BLUETOOTH_FRAME_MS)
                    index = (index + 1) % CONNECTING_FRAMES.size
                }
            }
            CONNECTING_FRAMES[index]
        }
    }
    IconTooltip(stringResource(R.string.menu_Bluetooth)) {
        Box(
            Modifier.fillMaxHeight().clickable(role = Role.Button, onClick = onClick).padding(CanzeTheme.dimens.appBarIconPadding),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(frame),
                contentDescription = stringResource(R.string.menu_Bluetooth),
                modifier = Modifier.width(CanzeTheme.dimens.appBarIconSize).fillMaxHeight(),
            )
        }
    }
}

private val CONNECTING_FRAMES = intArrayOf(
    R.drawable.bluetooth_0,
    R.drawable.bluetooth_1,
    R.drawable.bluetooth_2,
    R.drawable.bluetooth_3,
    R.drawable.bluetooth_2,
    R.drawable.bluetooth_1,
)

private const val BLUETOOTH_FRAME_MS = 200L

/** An item of the app bar's overflow menu. */
data class OverflowItem(val title: String, val onClick: () -> Unit)

/**
 * The overflow button of an activity menu with `showAsAction="never"` items, for the `actions` of
 * [ConnectionScaffold]: 36dp wide, 4dp from the end, a drop-down with [items].
 */
@Composable
fun OverflowMenu(items: List<OverflowItem>, modifier: Modifier = Modifier, tint: Color = CanzeTheme.colors.onAppBar) {
    val dimens = CanzeTheme.dimens
    var expanded by rememberSaveable { mutableStateOf(false) }
    IconTooltip(stringResource(R.string.more_options)) {
        Box(
            modifier
                .padding(end = dimens.overflowButtonEnd)
                .width(dimens.overflowButtonWidth)
                .fillMaxHeight()
                .clickable(role = Role.Button) { expanded = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_more_vert),
                contentDescription = stringResource(R.string.more_options),
                tint = tint,
            )
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                for (item in items) {
                    DropdownMenuItem(
                        text = { Text(item.title, style = CanzeTheme.text.settingTitle) },
                        onClick = {
                            expanded = false
                            item.onClick()
                        },
                    )
                }
            }
        }
    }
}

@PreviewAll
@Composable
private fun ConnectionScaffoldConnectedPreview() = CanzePreview(showWholeScreen = true) {
    ConnectionScaffold("Battery", ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {}
}

@PreviewAll
@Composable
private fun ConnectionScaffoldDisconnectedPreview() = CanzePreview(showWholeScreen = true) {
    ConnectionScaffold("Diagnostic Trouble Codes", ConnectionState.DISCONNECTED, onBack = {}, onBluetoothClick = {}) {}
}

@PreviewAll
@Composable
private fun ConnectionScaffoldActionsPreview() = CanzePreview(showWholeScreen = true) {
    ConnectionScaffold(
        "Driving info",
        ConnectionState.CONNECTED,
        onBack = {},
        onBluetoothClick = {},
        actions = { OverflowMenu(listOf(OverflowItem("Distance to destination") {})) },
    ) {}
}
