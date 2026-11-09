package lu.fisch.canze.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.components.BluetoothStateIcon
import lu.fisch.canze.ui.components.OverflowItem
import lu.fisch.canze.ui.components.OverflowMenu
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

private val ICON_SIZE = 40.dp
private val ICON_START = 16.dp
private val TITLE_START = 64.dp

/**
 * The app bar of the main menu (was the View action bar of the old main activity): tab icon, app name,
 * Bluetooth state icon, overflow menu with [items].
 */
@Composable
fun HomeAppBar(
    @DrawableRes icon: Int,
    connection: ConnectionState,
    onBluetoothClick: () -> Unit,
    items: List<OverflowItem>,
    modifier: Modifier = Modifier,
) {
    val colors = CanzeTheme.colors
    val dimens = CanzeTheme.dimens
    Surface(modifier, color = colors.appBar, contentColor = colors.onAppBar, shadowElevation = dimens.appBarElevation) {
        Row(Modifier.fillMaxWidth().height(dimens.appBarHeight), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(ICON_START))
            Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(ICON_SIZE))
            Text(
                stringResource(R.string.app_name),
                Modifier.weight(1f).padding(start = TITLE_START - ICON_START - ICON_SIZE),
                style = CanzeTheme.text.appBarTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BluetoothStateIcon(connection, onBluetoothClick)
            OverflowMenu(items)
        }
    }
}

@PreviewAll
@Composable
private fun HomeAppBarPreview() = CanzePreview {
    HomeAppBar(R.mipmap.ic_launcher, ConnectionState.CONNECTING, onBluetoothClick = {}, items = listOf(OverflowItem("Settings") {}))
}

@PreviewAll
@Composable
private fun HomeAppBarDisconnectedPreview() = CanzePreview {
    HomeAppBar(R.drawable.fragment_technical, ConnectionState.DISCONNECTED, onBluetoothClick = {}, items = emptyList())
}
