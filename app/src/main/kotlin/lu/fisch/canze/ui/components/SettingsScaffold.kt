package lu.fisch.canze.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import lu.fisch.canze.R
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * The app bar of the settings screens (`menu_settings`): back arrow, title, an overflow menu with
 * "Cancel"; no Bluetooth icon. [onBack] saves and leaves, [onCancel] leaves without saving.
 *
 * Plain `AppCompatActivity` screens without a menu pass no [onCancel] (no overflow button);
 * [showUp] false: no back arrow either (no `setDisplayHomeAsUpEnabled`), the title 16dp from the start.
 */
@Composable
fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    onCancel: (() -> Unit)?,
    modifier: Modifier = Modifier,
    showUp: Boolean = true,
    containerColor: Color = CanzeTheme.colors.background,
    appBarColor: Color = CanzeTheme.colors.appBar,
    onAppBarColor: Color = CanzeTheme.colors.onAppBar,
    content: @Composable () -> Unit,
) {
    val dimens = CanzeTheme.dimens
    Column(modifier.fillMaxSize().background(containerColor)) {
        Surface(color = appBarColor, contentColor = onAppBarColor, shadowElevation = dimens.appBarElevation) {
            Row(Modifier.fillMaxWidth().height(dimens.appBarHeight), verticalAlignment = Alignment.CenterVertically) {
                if (showUp) UpButton(onBack, onAppBarColor)
                Text(
                    title,
                    Modifier
                        .weight(1f)
                        .padding(start = if (showUp) dimens.appBarTitleStart - dimens.appBarHeight else dimens.appBarContentInset),
                    style = CanzeTheme.text.appBarTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (onCancel != null) OverflowMenu(onCancel, onAppBarColor)
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) { content() }
    }
}

@Composable
private fun UpButton(onBack: () -> Unit, tint: Color) {
    IconTooltip(stringResource(R.string.navigate_up)) {
        Box(
            Modifier.size(CanzeTheme.dimens.appBarHeight).clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.navigate_up),
                tint = tint,
            )
        }
    }
}

/** The overflow button with the "Cancel" item. */
@Composable
private fun OverflowMenu(onCancel: () -> Unit, tint: Color) {
    val colors = CanzeTheme.colors
    val dimens = CanzeTheme.dimens
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    Box {
        IconTooltip(stringResource(R.string.more_options)) {
            Box(
                Modifier.size(dimens.appBarOverflowWidth, dimens.appBarHeight).clickable(role = Role.Button) { menuOpen = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_more_vert),
                    contentDescription = stringResource(R.string.more_options),
                    tint = tint,
                )
            }
        }
        DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }, containerColor = colors.floating) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.default_Cancel), color = colors.onBackground, style = CanzeTheme.text.settingTitle) },
                onClick = {
                    menuOpen = false
                    onCancel()
                },
            )
        }
    }
}

@PreviewAll
@Composable
private fun SettingsScaffoldPreview() = CanzePreview(showWholeScreen = true) {
    SettingsScaffold("Custom buttons", onBack = {}, onCancel = {}) {}
}

@PreviewAll
@Composable
private fun SettingsScaffoldWithoutMenuPreview() = CanzePreview(showWholeScreen = true) {
    SettingsScaffold("CanZE", onBack = {}, onCancel = null, showUp = false) {}
}
