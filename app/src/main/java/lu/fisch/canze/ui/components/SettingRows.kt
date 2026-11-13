package lu.fisch.canze.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/*
 * Rows of a settings screen as `androidx.preference` draws them (`iconSpaceReserved="false"`):
 * 16dp from the start and the end, 16dp above and below the 16sp title and the 14sp summary.
 */

/** The classic colours, or the modern ones when the screen provides them. */
@Composable
@ReadOnlyComposable
private fun rowColors(): SettingRowColors = LocalSettingRowColors.current ?: CanzeTheme.colors.let {
    SettingRowColors(it.divider, it.settingAccent, it.onBackground, it.textSecondary, it.textDisabled)
}

/** A `PreferenceCategory` title in the accent colour; [divider]: the 1dp line above (all but the first category). */
@Composable
fun SettingCategory(title: String, modifier: Modifier = Modifier, divider: Boolean = true) {
    val dimens = CanzeTheme.dimens
    val colors = rowColors()
    Column(modifier.fillMaxWidth()) {
        if (divider) HorizontalDivider(thickness = dimens.listDivider, color = colors.divider)
        Text(
            title,
            Modifier.padding(
                start = CanzeTheme.spacing.setting,
                end = CanzeTheme.spacing.setting,
                top = dimens.settingCategoryTop,
                bottom = dimens.settingCategoryBottom,
            ),
            color = colors.accent,
            style = CanzeTheme.text.settingCategory,
        )
    }
}

/**
 * A `Preference`: [title], an optional [summary] below; [onClick] null for a row that cannot be
 * picked. A disabled row draws both texts in the disabled colour. [trailing] goes to the end (the switch).
 */
@Composable
fun SettingRow(
    title: String,
    summary: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    val clickable = if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier
    SettingRowLayout(title, summary, enabled, modifier.then(clickable), trailing)
}

/** A `SwitchPreference`: the row toggles the switch at its end. */
@Composable
fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
) {
    SettingRowLayout(
        title,
        summary,
        enabled = true,
        modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
    ) {
        // the modern style draws the Material switch
        if (LocalSettingRowColors.current != null) Switch(checked = checked, onCheckedChange = null) else CanzeSwitch(checked)
    }
}

@Composable
private fun SettingRowLayout(
    title: String,
    summary: String?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = rowColors()
    val spacing = CanzeTheme.spacing
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = spacing.setting, end = spacing.setting),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = CanzeTheme.dimens.settingPaddingVertical)) {
            Text(title, color = if (enabled) colors.title else colors.disabled, style = CanzeTheme.text.settingTitle)
            if (!summary.isNullOrEmpty()) {
                Text(
                    summary,
                    color = if (enabled) colors.summary else colors.disabled,
                    style = CanzeTheme.text.settingSummary,
                    maxLines = SUMMARY_MAX_LINES,
                )
            }
        }
        if (trailing != null) Box(Modifier.padding(start = spacing.setting)) { trailing() }
    }
}

/** `preference.xml`: the summary shows up to 10 lines. */
private const val SUMMARY_MAX_LINES = 10

/** The platform `Switch` of a `SwitchPreference` (only drawn; the row toggles it). */
@Composable
fun CanzeSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val colors = CanzeTheme.colors
    val dimens = CanzeTheme.dimens
    val travel = dimens.switchWidth - dimens.switchThumbInset * 2 - dimens.switchThumb
    Box(modifier.width(dimens.switchWidth).height(dimens.switchThumb + dimens.switchThumbInset * 2), contentAlignment = Alignment.CenterStart) {
        Box(
            Modifier
                .align(Alignment.Center)
                .size(dimens.switchTrackWidth, dimens.switchTrackHeight)
                .background(if (checked) colors.switchTrackOn else colors.switchTrackOff, CircleShape),
        )
        Box(
            Modifier
                .offset(x = dimens.switchThumbInset + if (checked) travel else 0.dp)
                .size(dimens.switchThumb)
                .shadow(dimens.switchThumbElevation, CircleShape)
                .background(if (checked) colors.settingAccent else colors.switchThumbOff, CircleShape),
        )
    }
}

@PreviewAll
@Composable
private fun SettingRowsPreview() = CanzePreview {
    Column {
        SettingCategory("Device", divider = false)
        SettingRow("Remote device", "WiFi ELM327\n192.168.0.10:35000", onClick = {})
        SettingRow("Device Type", "ELM327Wifi", onClick = {}, enabled = false)
        SettingSwitchRow("Use ISOTP fields", checked = true, onCheckedChange = {})
        SettingCategory("Car")
        SettingSwitchRow("Distance unit", checked = false, onCheckedChange = {}, summary = "Kilometers")
    }
}
