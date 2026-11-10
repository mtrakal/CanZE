package lu.fisch.canze.ui.driving

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lu.fisch.canze.ui.components.BarStyle
import lu.fisch.canze.ui.components.CanzeProgressBar
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * A value card of the modern driving screen: label (12 sp), value (24 sp, tabular) and unit (14 sp)
 * on one baseline. [onClick] makes the whole card a button (it is taller than the 48 dp touch target).
 */
@Composable
fun ValueCard(label: String, value: String, unit: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    Column(
        modifier
            .clip(ModernShapeTokens.card)
            .background(scheme.surfaceContainer)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = CARD_PADDING_H, vertical = CARD_PADDING_V),
    ) {
        Text(label, style = type.label, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row {
            Text(value, Modifier.alignByBaseline(), style = type.valueChip, color = scheme.onSurface, maxLines = 1)
            if (unit.isNotEmpty()) {
                Text(unit, Modifier.alignByBaseline(), style = type.cardTitle, color = scheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/**
 * A card with a bar: label and value (20 sp) in a row, then [content] (the bars) below it.
 */
@Composable
fun BarCard(label: String, value: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    Column(
        modifier
            .fillMaxWidth()
            .clip(ModernShapeTokens.card)
            .background(scheme.surfaceContainer)
            .padding(CARD_PADDING_H, CARD_PADDING_V),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                Modifier.weight(1f),
                style = type.label,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(value, style = type.valueChip.copy(fontSize = BAR_VALUE_SP.sp, lineHeight = BAR_VALUE_LINE_SP.sp), color = scheme.onSurface, maxLines = 1)
        }
        Spacer(Modifier.height(BAR_GAP))
        content()
    }
}

/** The braking bar (with the thin "aim" bar under it) left, the accelerating bar right, as the classic screen. */
@Composable
fun TorqueBars(brakeProgress: Int, maxBrakeProgress: Int, accelProgress: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth()) {
        Column(Modifier.weight(BRAKE_WEIGHT)) {
            CanzeProgressBar(brakeProgress, BRAKE_MAX, BarStyle.DECEL, height = BAR_HEIGHT)
            CanzeProgressBar(maxBrakeProgress, BRAKE_MAX, BarStyle.DECEL_AIM, Modifier.padding(top = AIM_GAP), height = AIM_HEIGHT)
        }
        CanzeProgressBar(accelProgress, ACCEL_MAX, BarStyle.ACCEL, Modifier.weight(ACCEL_WEIGHT), height = BAR_HEIGHT)
    }
}

/** Pedal bar, full width: the bar of a [BarCard]. */
@Composable
fun PedalBar(progress: Int, max: Int, modifier: Modifier = Modifier) {
    CanzeProgressBar(progress, max, BarStyle.CANZE, modifier.fillMaxWidth(), height = BAR_HEIGHT)
}

/** A row of cards, [CARD_GAP] apart; the cards share the width by their weights. */
@Composable
fun CardRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CARD_GAP), content = content)
}

/** The bar height of the torque and pedal bars (dp). */
private val BAR_HEIGHT = 12.dp
private val AIM_HEIGHT = 4.dp
private val AIM_GAP = 4.dp
private val BAR_GAP = 8.dp
private val CARD_PADDING_H = 12.dp
private val CARD_PADDING_V = 8.dp
private val CARD_GAP = 8.dp

/** Value of the [BarCard]s: 20 sp, in the chip style. */
private const val BAR_VALUE_SP = 20
private const val BAR_VALUE_LINE_SP = 24

/** `layout_weight` of the braking and accelerating torque bars: the bars' maximum torques. */
private const val BRAKE_WEIGHT = 1536f
private const val ACCEL_WEIGHT = 2048f
private const val BRAKE_MAX = 1536
private const val ACCEL_MAX = 2048

@PreviewAll
@Composable
private fun ValueCardPreview() = CanzePreview {
    ModernTheme {
        ValueCard("Instant Consumption", "15.8", " kWh/100km", Modifier.fillMaxWidth(0.5f))
    }
}

@PreviewAll
@Composable
private fun ValueCardClickablePreview() = CanzePreview {
    ModernTheme {
        ValueCard("Distance to destination", "60", " km", Modifier.fillMaxWidth(0.5f), onClick = {})
    }
}

@PreviewAll
@Composable
private fun BarCardPreview() = CanzePreview {
    ModernTheme {
        BarCard("Pedal position", "32%", Modifier.fillMaxWidth()) { PedalBar(40, 125) }
    }
}

@PreviewAll
@Composable
private fun TorqueBarsPreview() = CanzePreview {
    ModernTheme {
        BarCard("Wheel Torque", "700 Nm", Modifier.fillMaxWidth()) { TorqueBars(0, 600, 700) }
    }
}
