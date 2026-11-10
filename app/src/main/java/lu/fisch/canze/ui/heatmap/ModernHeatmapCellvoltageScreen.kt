package lu.fisch.canze.ui.heatmap

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.abs
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.heatmap.CellVoltages
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.driving.CardRow
import lu.fisch.canze.ui.driving.ValueCard
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.DataColors
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern voltage heatmap (spec 7.3): the same [HeatmapCellvoltageViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernHeatmapCellvoltageRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HeatmapCellvoltageViewModel = viewModel {
        val container = CanZeApplication.container
        HeatmapCellvoltageViewModel(container.observeCellVoltages, container.currentCar())
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.HeatmapCellvoltage.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernHeatmapCellvoltageScreen(state, { viewModel.onIntent(HeatmapCellvoltageIntent.SelectCell(it)) }, rememberDebugText())
    }
}

/**
 * Lowest, highest and difference, the cells (one module per row, with the number of its first cell),
 * then the card of the tapped cell ([onSelect] with its index) or a hint, and the debug line.
 */
@Composable
fun ModernHeatmapCellvoltageScreen(state: HeatmapCellvoltageState, onSelect: (Int) -> Unit, debugText: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
    ) {
        CardRow {
            SummaryCard(stringResource(R.string.label_CellVoltageBottom), state.lowest, Modifier.weight(1f))
            SummaryCard(stringResource(R.string.label_CellVoltageDelta), state.difference, Modifier.weight(1f))
            SummaryCard(stringResource(R.string.label_CellVoltageTop), state.highest, Modifier.weight(1f))
        }
        Spacer(Modifier.height(GAP))
        CellGrid(
            state,
            onSelect,
            Modifier
                .fillMaxWidth()
                .weight(1f),
        )
        Spacer(Modifier.height(GAP))
        val detail = state.selectedCell
        if (detail != null) {
            CellCard(detail)
        } else {
            Text(
                stringResource(R.string.heatmap_cell_hint),
                Modifier.fillMaxWidth(),
                style = ModernTheme.type.label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        DebugLine(debugText)
    }
}

/** A summary value; its long label may take two lines. */
@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    Column(
        modifier
            .clip(ModernShapeTokens.card)
            .background(scheme.surfaceContainer)
            .padding(horizontal = CARD_PADDING_H, vertical = CARD_PADDING_V),
    ) {
        Text(label, style = type.label, color = scheme.onSurfaceVariant, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
        Text(value, style = type.valueChipCompact, color = scheme.onSurface, maxLines = 1)
    }
}

/** 12 rows of 8 (ZOE) or 6 (Spring) cells sharing the height; the selected cell has an outline. */
@Composable
private fun CellGrid(state: HeatmapCellvoltageState, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val perRow = state.cellsPerRow.coerceAtLeast(1)
    val spread = state.cells.maxOfOrNull { abs(it.delta) }?.coerceAtLeast(1) ?: 1
    val scheme = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(CELL_GAP)) {
        state.cells.chunked(perRow).forEachIndexed { row, rowCells ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(CELL_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    (row * perRow + 1).toString(),
                    Modifier.width(ROW_NUMBER_WIDTH),
                    style = ModernTheme.type.label,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
                rowCells.forEachIndexed { column, cell ->
                    val index = row * perRow + column
                    HeatCellBox(
                        cell,
                        selected = state.selected == index,
                        color = heatColor(cell.delta, spread, scheme.outline),
                        onClick = { onSelect(index) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag(cellTag(index)),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeatCellBox(cell: HeatCell, selected: Boolean, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .clip(ModernShapeTokens.small)
            .background(color)
            .then(if (selected) Modifier.border(SELECTED_BORDER, scheme.onSurface, ModernShapeTokens.small) else Modifier)
            .selectable(selected = selected, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            cell.text,
            style = ModernTheme.type.valueChip.copy(fontSize = CELL_TEXT_SP.sp, lineHeight = CELL_LINE_SP.sp),
            color = scheme.onSurface,
            textDecoration = if (cell.underline) TextDecoration.Underline else null,
            maxLines = 1,
        )
    }
}

/** The tapped cell: number, voltage, deviation from the mean, module and balancing. */
@Composable
private fun CellCard(detail: CellDetail) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.heatmap_cell_title, detail.number),
            Modifier.padding(bottom = TITLE_BOTTOM),
            style = ModernTheme.type.cardTitle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        CardRow {
            ValueCard(stringResource(R.string.heatmap_cell_voltage), detail.voltage, unit = "", modifier = Modifier.weight(1f))
            ValueCard(stringResource(R.string.heatmap_cell_deviation), detail.deviation, unit = "", modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(GAP))
        CardRow {
            ValueCard(stringResource(R.string.heatmap_cell_module), detail.module.toString(), unit = "", modifier = Modifier.weight(1f))
            ValueCard(
                stringResource(R.string.heatmap_cell_balancing),
                stringResource(if (detail.balancing) R.string.default_Yes else R.string.default_No),
                unit = "",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * The heat colour (canvas export 1.2): the mean is the outline role at 45 %, towards the extremes it
 * goes to [DataColors.heatHigh] (above the mean) or [DataColors.heatLow] (below), 55 to 100 % opaque.
 * [spread] is the largest distance from the mean of all cells, in the same colour ticks as [delta].
 */
internal fun heatColor(delta: Int, spread: Int, outline: Color): Color {
    val mean = outline.copy(alpha = MEAN_ALPHA)
    if (delta == 0) return mean
    val fraction = (abs(delta).toFloat() / spread).coerceIn(0f, 1f)
    val extreme = (if (delta > 0) DataColors.heatHigh else DataColors.heatLow)
        .copy(alpha = EXTREME_MIN_ALPHA + (1f - EXTREME_MIN_ALPHA) * fraction)
    return lerp(mean, extreme, fraction)
}

/** The test tag of the cell [index]. */
internal fun cellTag(index: Int): String = "heatCell$index"

private const val MEAN_ALPHA = 0.45f
private const val EXTREME_MIN_ALPHA = 0.55f
private const val CELL_TEXT_SP = 11
private const val CELL_LINE_SP = 14
private val CELL_GAP = 3.dp
private val ROW_NUMBER_WIDTH = 22.dp
private val SELECTED_BORDER = 2.dp
private val GAP = 8.dp
private val TITLE_BOTTOM = 4.dp
private val SCREEN_VERTICAL = 12.dp
private val CARD_PADDING_H = 12.dp
private val CARD_PADDING_V = 8.dp

@PreviewAll
@Composable
private fun ModernHeatmapCellvoltageScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        val voltages = List(96) { 3.9 + (it % 7) * 0.001 }
        val state = HeatmapCellvoltageViewModel.next(HeatmapCellvoltageState(Car.ZOE_R90), CellVoltages(voltages, List(96) { it == 20 }))
        ModernHeatmapCellvoltageScreen(state.copy(selected = 20), onSelect = {}, debugText = "#Debug")
    }
}
