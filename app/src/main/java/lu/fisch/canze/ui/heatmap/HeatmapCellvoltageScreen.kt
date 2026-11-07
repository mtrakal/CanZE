package lu.fisch.canze.ui.heatmap

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.heatmap.CellVoltages
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.TableCell
import lu.fisch.canze.ui.components.TableRowSpec
import lu.fisch.canze.ui.components.ViewTable
import lu.fisch.canze.ui.components.labelValueRow
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The voltage heatmap (was `HeatmapCellvoltageActivity`). */
@Composable
fun HeatmapCellvoltageRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HeatmapCellvoltageViewModel = viewModel {
        val container = CanZeApplication.container
        HeatmapCellvoltageViewModel(container.observeCellVoltages, container.currentCar())
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.HeatmapCellvoltage.title, onBack, onBluetoothClick, modifier) {
        HeatmapCellvoltageScreen(state, rememberDebugText())
    }
}

/**
 * `activity_heatmap_cellvoltage.xml` / `activity_heatmap_cellvoltage_spring.xml` 1:1: highest,
 * lowest and difference, then 12 rows of the number of the first cell and 8 (ZOE) or 6 (Spring)
 * cells (10sp, the button colour shifted by the distance to the mean, underlined while balancing),
 * the debug line.
 */
@Composable
fun HeatmapCellvoltageScreen(state: HeatmapCellvoltageState, debugText: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .padding(CanzeTheme.spacing.screen),
    ) {
        ViewTable(
            listOf(
                labelValueRow(stringResource(R.string.label_CellVoltageTop), state.highest),
                labelValueRow(stringResource(R.string.label_CellVoltageBottom), state.lowest),
                labelValueRow(stringResource(R.string.label_CellVoltageDelta), state.difference),
            ),
        )
        CellTable(
            state,
            Modifier
                .fillMaxWidth()
                .weight(1f),
        )
        DebugLine(debugText)
    }
}

/** The cells, one module per row, all columns stretched equally (`stretchColumns="*"`). */
@Composable
private fun CellTable(state: HeatmapCellvoltageState, modifier: Modifier = Modifier) {
    val style = CanzeTheme.text.tiny
    val cells = state.cells.map { heatCell(it, style) }
    val perRow = state.cellsPerRow
    ViewTable(
        cells.chunked(perRow).mapIndexed { row, rowCells ->
            val number = TableCell((row * perRow + 1).toString(), gravity = Alignment.Center, fillHeight = true)
            TableRowSpec(listOf(number) + rowCells, weight = 1f)
        },
        modifier,
        stretchAllColumns = true,
    )
}

@PreviewAll
@Composable
private fun HeatmapCellvoltageScreenPreview() = CanzePreview {
    val voltages = List(96) { 3.9 + (it % 7) * 0.001 }
    HeatmapCellvoltageScreen(
        state = HeatmapCellvoltageViewModel.next(
            HeatmapCellvoltageState(Car.ZOE_R90),
            CellVoltages(voltages, List(96) { it == 20 }),
        ),
        debugText = "#Debug",
    )
}
