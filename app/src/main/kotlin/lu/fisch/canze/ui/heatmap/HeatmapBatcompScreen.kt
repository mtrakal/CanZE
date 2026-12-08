package lu.fisch.canze.ui.heatmap

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.ui.components.ButtonShades
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.TableCell
import lu.fisch.canze.ui.components.TableRowSpec
import lu.fisch.canze.ui.components.ViewTable
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The temperature heatmap (was `HeatmapBatcompActivity`). */
@Composable
fun HeatmapBatcompRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HeatmapBatcompViewModel = viewModel { HeatmapBatcompViewModel(CanZeApplication.container.observeCompartmentTemperatures) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.HeatmapBatcomp.title, onBack, onBluetoothClick, modifier) {
        HeatmapBatcompScreen(state, rememberDebugText())
    }
}

/**
 * `activity_heatmap_batcomp.xml` 1:1: 4 × 3 compartments filling the screen (48sp, the button
 * colour shifted warmer or colder than the mean), the debug line.
 */
@Composable
fun HeatmapBatcompScreen(state: HeatmapBatcompState, debugText: String, modifier: Modifier = Modifier) {
    val style = CanzeTheme.text.valueHuge
    val cells = state.cells.map { heatCell(it, style) }
    Column(
        modifier
            .fillMaxSize()
            .padding(CanzeTheme.spacing.screen),
    ) {
        ViewTable(
            cells.chunked(COLUMNS).map { TableRowSpec(it, weight = 1f) },
            Modifier
                .fillMaxWidth()
                .weight(1f),
            stretchAllColumns = true,
        )
        DebugLine(debugText)
    }
}

private const val COLUMNS = 3

/** A heatmap `TextView`: centred, 2dp margin, filling its row, background from the delta to the mean. */
@Composable
internal fun heatCell(cell: HeatCell, style: TextStyle): TableCell {
    val base = CanzeTheme.colors.button.toArgb()
    return TableCell(
        cell.text,
        gravity = Alignment.Center,
        style = style,
        background = Color(ButtonShades.heat(base, cell.delta)),
        margin = CanzeTheme.spacing.tiny,
        fillHeight = true,
        underline = cell.underline,
    )
}

@PreviewAll
@Composable
private fun HeatmapBatcompScreenPreview() = CanzePreview {
    HeatmapBatcompScreen(
        state = HeatmapBatcompViewModel.cells(listOf(15.0, 16.0, 17.0, 15.0, 14.0, 15.0, 16.0, 15.0, 15.0, 13.0, 15.0, 15.0)),
        debugText = "#Debug",
    )
}
