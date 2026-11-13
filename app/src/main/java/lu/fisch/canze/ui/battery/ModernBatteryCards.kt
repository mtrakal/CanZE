package lu.fisch.canze.ui.battery

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import lu.fisch.canze.R
import lu.fisch.canze.domain.battery.BatteryStatus
import lu.fisch.canze.ui.heatmap.HeatCell
import lu.fisch.canze.ui.heatmap.HeatmapCellvoltageState
import lu.fisch.canze.ui.heatmap.heatColor
import lu.fisch.canze.ui.modern.PlotAxis
import lu.fisch.canze.ui.modern.PlotSeries
import lu.fisch.canze.ui.modern.TimePlot
import lu.fisch.canze.ui.theme.modern.DataColors
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme

/* The cards of the modern battery screen ([ModernBatteryScreen]). */

/** A whole number with [unit], or "-" without a value. */
private fun whole(value: Double, unit: String = ""): String =
    if (value.isFinite()) String.format(Locale.getDefault(), "%d", value.roundToInt()) + unit else DASH

/** A card of this screen: a surfaceContainer box with the [title] (14 sp) on top, then [content]. */
@Composable
private fun BatteryCard(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    titleLines: Int = 1,
    trailing: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(ModernShapeTokens.card)
            .background(scheme.surfaceContainer)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(CARD_PADDING),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                Modifier.weight(1f),
                style = ModernTheme.type.cardTitle,
                color = scheme.onSurface,
                maxLines = titleLines,
                overflow = TextOverflow.Ellipsis,
            )
            trailing()
        }
        Spacer(Modifier.height(TITLE_GAP))
        content()
    }
}

/** State of health: a ring with the percentage in it. */
@Composable
internal fun HealthCard(health: Double, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    BatteryCard(stringResource(R.string.label_SOH), modifier.fillMaxHeight(), titleLines = 2) {
        Box(Modifier.size(RING_SIZE).align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(RING_SIZE)) {
                val stroke = RING_STROKE.toPx()
                val inset = stroke / 2
                val arc = Size(size.width - stroke, size.height - stroke)
                drawArc(scheme.outlineVariant, 0f, FULL_CIRCLE, false, Offset(inset, inset), arc, style = Stroke(stroke))
                if (health.isFinite()) {
                    val sweep = (health.coerceIn(0.0, PERCENT) / PERCENT * FULL_CIRCLE).toFloat()
                    drawArc(scheme.primary, START_ANGLE, sweep, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
                }
            }
            Text(whole(health, "%"), style = ModernTheme.type.cardTitle, color = scheme.onSurface, maxLines = 1)
        }
    }
}

/** Real and user state of charge: a bar and a value each, in the colours of the plot below. */
@Composable
internal fun ChargeCard(status: BatteryStatus?, modifier: Modifier = Modifier) {
    BatteryCard(stringResource(R.string.graph_RealIndicatedSoc), modifier) {
        SocBar(stringResource(R.string.battery_soc_user), status?.userStateOfCharge ?: Double.NaN, DataColors.socUser)
        Spacer(Modifier.height(BAR_GAP))
        SocBar(stringResource(R.string.battery_soc_real), status?.realStateOfCharge ?: Double.NaN, DataColors.socReal)
    }
}

@Composable
private fun SocBar(label: String, value: Double, color: Color) {
    val scheme = MaterialTheme.colorScheme
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(label, Modifier.weight(1f), style = ModernTheme.type.label, color = scheme.onSurfaceVariant, maxLines = 1)
            Text(whole(value), style = ModernTheme.type.valueChipCompact, color = scheme.onSurface, maxLines = 1)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(BAR_HEIGHT)
                .clip(ModernShapeTokens.full)
                .background(scheme.outlineVariant),
        ) {
            if (value.isFinite()) {
                Box(
                    Modifier
                        .fillMaxWidth((value / PERCENT).coerceIn(0.0, 1.0).toFloat())
                        .fillMaxHeight()
                        .clip(ModernShapeTokens.full)
                        .background(color),
                )
            }
        }
    }
}

/** The cells, 12 per row, coloured as the voltage heatmap; lowest, difference and highest; the legend. */
@Composable
internal fun CellCard(cells: HeatmapCellvoltageState, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val spread = cells.cells.maxOfOrNull { abs(it.delta) }?.coerceAtLeast(1) ?: 1
    BatteryCard(
        stringResource(R.string.graph_CellVoltages),
        Modifier.fillMaxWidth(),
        onClick = onClick,
        trailing = {
            Text(
                pluralStringResource(R.plurals.battery_cells_count, cells.cells.size, cells.cells.size),
                style = ModernTheme.type.label,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(CELL_GAP)) {
            cells.cells.chunked(CELLS_PER_ROW).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
                    row.forEach { cell ->
                        Box(
                            Modifier
                                .weight(1f)
                                .height(CELL_HEIGHT)
                                .clip(CELL_SHAPE)
                                .background(heatColor(cell.delta, spread, scheme.outline)),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(TITLE_GAP))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            Summary(stringResource(R.string.label_CellVoltageBottom), cells.lowest, Modifier.weight(1f))
            Summary(stringResource(R.string.label_CellVoltageDelta), cells.difference, Modifier.weight(1f))
            Summary(stringResource(R.string.label_CellVoltageTop), cells.highest, Modifier.weight(1f))
        }
        Spacer(Modifier.height(TITLE_GAP))
        Row(horizontalArrangement = Arrangement.spacedBy(LEGEND_GAP), verticalAlignment = Alignment.CenterVertically) {
            Legend(stringResource(R.string.heat_legend_low), DataColors.heatLow)
            Legend(stringResource(R.string.heat_legend_mean), scheme.outline.copy(alpha = MEAN_ALPHA))
            Legend(stringResource(R.string.heat_legend_high), DataColors.heatHigh)
        }
    }
}

@Composable
private fun Summary(label: String, value: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier) {
        Text(label, style = ModernTheme.type.label, color = scheme.onSurfaceVariant, maxLines = 2, minLines = 2)
        Text(value, style = ModernTheme.type.cardTitle, color = scheme.onSurface, maxLines = 1)
    }
}

@Composable
private fun Legend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(LEGEND_SWATCH)
                .clip(CELL_SHAPE)
                .background(color),
        )
        Text(label, Modifier.padding(start = LEGEND_LABEL_GAP), style = ModernTheme.type.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The 12 module temperatures in 2 rows of 6 tiles, coloured as the temperature heatmap. */
@Composable
internal fun TemperatureCard(temperatures: List<HeatCell>, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val spread = temperatures.maxOfOrNull { abs(it.delta) }?.coerceAtLeast(1) ?: 1
    BatteryCard(stringResource(R.string.graph_ModuleTemperatures), Modifier.fillMaxWidth(), onClick = onClick) {
        if (temperatures.isEmpty()) {
            Text(DASH, style = ModernTheme.type.cardTitle, color = scheme.onSurfaceVariant)
        }
        Column(verticalArrangement = Arrangement.spacedBy(CELL_GAP)) {
            temperatures.chunked(MODULES_PER_ROW).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
                    row.forEach { cell ->
                        Box(
                            Modifier
                                .weight(1f)
                                .height(MODULE_HEIGHT)
                                .clip(ModernShapeTokens.small)
                                .background(heatColor(-cell.delta, spread, scheme.outline)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(cell.text.takeUnless { it == NAN } ?: DASH, style = ModernTheme.type.cardTitle, color = scheme.onSurface, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/** Real and user SOC of the last 30 minutes, 0 to 120 %, the legend under it. */
@Composable
internal fun SocPlotCard(history: List<SocSample>) {
    val minutes = (BatteryViewModel.HISTORY_MS / MINUTE_MS).toInt()
    BatteryCard(
        stringResource(R.string.graph_RealIndicatedSoc),
        Modifier.fillMaxWidth(),
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(LEGEND_GAP)) {
                Legend(stringResource(R.string.battery_soc_real), DataColors.socReal)
                Legend(stringResource(R.string.battery_soc_user), DataColors.socUser)
            }
        },
    ) {
        TimePlot(
            series = listOf(
                PlotSeries(history.map { it.timeMs to it.real }, DataColors.socReal, label = stringResource(R.string.battery_soc_real)),
                PlotSeries(history.map { it.timeMs to it.user }, DataColors.socUser, label = stringResource(R.string.battery_soc_user)),
            ),
            title = stringResource(R.string.graph_RealIndicatedSoc),
            nowMs = history.lastOrNull()?.timeMs ?: 0L,
            windowMs = BatteryViewModel.HISTORY_MS,
            axis = PlotAxis(0.0, SOC_AXIS_MAX, SOC_TICKS),
            xLabels = listOf(
                stringResource(R.string.plot_minutes_ago, minutes),
                stringResource(R.string.plot_minutes_ago, minutes / 2),
                stringResource(R.string.plot_now),
            ),
            plotHeight = PLOT_HEIGHT,
        )
    }
}

/** The "Q & A" help text with its links (the info bar of the classic screen). */
@Composable
internal fun QaLink(onLink: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val source = stringResource(R.string.help_QA)
    val linkStyle = TextLinkStyles(SpanStyle(color = scheme.primary, textDecoration = TextDecoration.Underline))
    val text = remember(source, linkStyle) {
        AnnotatedString.fromHtml(source, linkStyle) { link -> (link as? LinkAnnotation.Url)?.let { onLink(it.url) } }
    }
    Text(text, Modifier.fillMaxWidth(), style = ModernTheme.type.label, color = scheme.onSurfaceVariant)
}

private const val DASH = "-"
private const val NAN = "NaN"
private const val PERCENT = 100.0
private const val FULL_CIRCLE = 360f
private const val START_ANGLE = -90f
private const val CELLS_PER_ROW = 12
private const val MODULES_PER_ROW = 6
private const val MEAN_ALPHA = 0.45f
private const val MINUTE_MS = 60_000L
private const val SOC_AXIS_MAX = 120.0
private val SOC_TICKS = listOf(0.0, 40.0, 80.0, 120.0)
private val GAP = 8.dp
private val CARD_PADDING = 10.dp
private val TITLE_GAP = 6.dp
private val RING_SIZE = 64.dp
private val RING_STROKE = 8.dp
private val BAR_HEIGHT = 8.dp
private val BAR_GAP = 6.dp
private val CELL_GAP = 3.dp
private val CELL_HEIGHT = 12.dp

/** Cells of the small heatmap: radius 5 (canvas export 3.3). */
private val CELL_SHAPE = RoundedCornerShape(5.dp)
private val MODULE_HEIGHT = 28.dp
private val LEGEND_GAP = 12.dp
private val LEGEND_SWATCH = 10.dp
private val LEGEND_LABEL_GAP = 4.dp
private val PLOT_HEIGHT = 92.dp
