package lu.fisch.canze.ui.modern

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * A value tile: the label (12 sp, always two lines so tiles in a row line up) over the value (24 sp)
 * and its [unit] (not after "-"); [alarm] puts it on errorContainer.
 */
@Composable
fun ValueTile(label: String, value: String, modifier: Modifier = Modifier, unit: String = "", alarm: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val content = if (alarm) scheme.onErrorContainer else scheme.onSurface
    Column(
        modifier
            .clip(ModernShapeTokens.card)
            .background(if (alarm) scheme.errorContainer else scheme.surfaceContainer)
            .padding(TILE_PADDING),
    ) {
        Text(
            label,
            style = ModernTheme.type.label,
            color = if (alarm) content else scheme.onSurfaceVariant,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row {
            Text(value, Modifier.alignByBaseline(), style = ModernTheme.type.valueChip, color = content, maxLines = 1)
            if (unit.isNotEmpty() && value != NO_VALUE) {
                Text(unit, Modifier.alignByBaseline(), style = ModernTheme.type.cardTitle, color = content, maxLines = 1)
            }
        }
    }
}

private const val NO_VALUE = "-"
private val TILE_PADDING = 12.dp

@PreviewAll
@Composable
private fun ValueTilePreview() = CanzePreview {
    ModernTheme {
        ValueTile("Available range", "168", Modifier.fillMaxWidth(0.5f).padding(16.dp), unit = " km")
    }
}

@PreviewAll
@Composable
private fun ValueTileAlarmPreview() = CanzePreview {
    ModernTheme {
        ValueTile("Max battery charge/regen kW", "11.5", Modifier.fillMaxWidth(0.5f).padding(16.dp), alarm = true)
    }
}
