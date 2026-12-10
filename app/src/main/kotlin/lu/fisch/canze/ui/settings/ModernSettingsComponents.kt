package lu.fisch.canze.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lu.fisch.canze.R
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The shape of row [index] of [count]: big corners outside, small ones between the rows (Android 16 grouped list). */
internal fun groupShape(index: Int, count: Int): Shape = RoundedCornerShape(
    topStart = if (index == 0) SettingsDimens.outer else SettingsDimens.inner,
    topEnd = if (index == 0) SettingsDimens.outer else SettingsDimens.inner,
    bottomStart = if (index == count - 1) SettingsDimens.outer else SettingsDimens.inner,
    bottomEnd = if (index == count - 1) SettingsDimens.outer else SettingsDimens.inner,
)

/** A card of rows; each row gets its shape from [groupShape]. */
@Composable
internal fun SettingsGroup(vararg rows: @Composable (Shape) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(SettingsDimens.gap)) {
        rows.forEachIndexed { index, row -> row(groupShape(index, rows.size)) }
    }
}

/** A row of a group: icon tile, title and summary, [trailing] at the end, [below] under the texts (segmented buttons, a bar). */
@Composable
internal fun GroupRow(
    shape: Shape,
    @DrawableRes icon: Int,
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    onClick: (() -> Unit)? = null,
    titleColor: Color = Color.Unspecified,
    trailing: @Composable (() -> Unit)? = null,
    below: @Composable (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainer)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = SettingsDimens.rowPadding, vertical = SettingsDimens.rowVertical),
        verticalArrangement = Arrangement.spacedBy(SettingsDimens.rowVertical),
    ) {
        Row(
            Modifier.heightIn(min = SettingsDimens.tile),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SettingsDimens.rowPadding),
        ) {
            Box(
                Modifier.size(SettingsDimens.tile).clip(RoundedCornerShape(SettingsDimens.tileCorner)).background(scheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = scheme.onSecondaryContainer)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SettingsDimens.textGap)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = titleColor)
                if (summary != null) Text(summary, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
            trailing?.invoke()
        }
        below?.invoke()
    }
}

/** The switch at the end of a row. */
@Composable
internal fun SettingSwitch(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        modifier = modifier,
        thumbContent = if (checked) {
            { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(SettingsDimens.rowPadding)) }
        } else {
            null
        },
    )
}

/** A short choice in place of a list dialog: segmented buttons, [selected] is the index. */
@Composable
internal fun SegmentedChoice(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        labels.forEachIndexed { index, label ->
            SegmentedButton(
                selected = index == selected,
                onClick = { onSelect(index) },
                shape = SegmentedButtonDefaults.itemShape(index, labels.size),
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

/** Modern or classic, as two small pictures of the home screen. */
@Composable
internal fun StyleTiles(modern: Boolean, onSelect: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SettingsDimens.rowVertical)) {
        listOf(true to R.string.label_UiStyleModern, false to R.string.label_UiStyleClassic).forEach { (isModern, label) ->
            val selected = isModern == modern
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(SettingsDimens.rowPadding))
                    .border(BorderStroke(2.dp, if (selected) scheme.primary else Color.Transparent), RoundedCornerShape(SettingsDimens.rowPadding))
                    .background(scheme.surfaceContainerHigh)
                    .selectable(selected = selected, role = Role.RadioButton) { onSelect(isModern) }
                    .padding(8.dp),
            ) {
                StylePicture(isModern)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    if (selected) Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(18.dp), tint = scheme.primary)
                }
            }
        }
    }
}

@Composable
private fun StylePicture(modern: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().height(68.dp).clip(RoundedCornerShape(10.dp)).background(scheme.surface).padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (modern) {
            Box(Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(7.dp)).background(scheme.primaryContainer))
            repeat(2) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(2) { Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(5.dp)).background(scheme.surfaceContainerHighest)) }
                }
            }
        } else {
            Box(Modifier.fillMaxWidth().height(8.dp).background(scheme.surfaceContainerHighest))
            repeat(CLASSIC_PICTURE_ROWS) {
                Box(Modifier.fillMaxWidth().height(7.dp).border(BorderStroke(1.dp, scheme.outlineVariant), RoundedCornerShape(0.dp)))
            }
        }
    }
}

/** The three colour bands of the driving screens: ECO up to [ecoKw], high from [highKw], on a 0..[maxKw] scale. */
@Composable
internal fun LimitsBar(ecoKw: Int, highKw: Int, modifier: Modifier = Modifier, maxKw: Int = LIMITS_MAX_KW) {
    val eco = ModernTheme.eco
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth().height(SettingsDimens.bar).clip(RoundedCornerShape(SettingsDimens.bar / 2))) {
            Box(Modifier.weight(ecoKw.toFloat()).height(SettingsDimens.bar).background(eco.eco))
            Box(Modifier.weight((highKw - ecoKw).coerceAtLeast(1).toFloat()).height(SettingsDimens.bar).background(eco.normal))
            Box(Modifier.weight((maxKw - highKw).coerceAtLeast(1).toFloat()).height(SettingsDimens.bar).background(eco.high))
        }
        Row(Modifier.fillMaxWidth()) {
            Text("0", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Spacer(Modifier.weight(ecoKw.toFloat()))
            Text(stringResource(R.string.settings_kw, ecoKw), style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.weight((highKw - ecoKw).coerceAtLeast(1).toFloat()))
            Text(stringResource(R.string.settings_kw, highKw), style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.weight((maxKw - highKw).coerceAtLeast(1).toFloat()))
            Text(maxKw.toString(), Modifier.width(24.dp), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        }
    }
}

/** The end of the limits bar: the top of [lu.fisch.canze.domain.driving.eco.EcoThresholds.HIGH_RANGE]. */
private const val LIMITS_MAX_KW = 80

/** The list rows in the picture of the classic style. */
private const val CLASSIC_PICTURE_ROWS = 4

@PreviewAll
@Composable
private fun SettingsGroupPreview() = CanzePreview {
    ModernTheme {
        SettingsGroup(
            { GroupRow(it, R.drawable.ic_palette, "Theme", below = { SegmentedChoice(listOf("System", "Light", "Dark"), 0, {}) }) },
            { GroupRow(it, R.drawable.ic_grid, "App style", summary = "Classic keeps the old tabs", below = { StyleTiles(modern = true, onSelect = {}) }) },
            { GroupRow(it, R.drawable.ic_shield, "Safe driving mode", trailing = { SettingSwitch(checked = true, onChange = {}) }) },
            { GroupRow(it, R.drawable.ic_speed, "Colour limits", below = { LimitsBar(15, 40) }) },
        )
    }
}
