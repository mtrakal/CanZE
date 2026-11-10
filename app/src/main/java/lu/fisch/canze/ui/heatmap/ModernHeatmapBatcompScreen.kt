package lu.fisch.canze.ui.heatmap

import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.abs
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern temperature heatmap: the same [HeatmapBatcompViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernHeatmapBatcompRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HeatmapBatcompViewModel = viewModel { HeatmapBatcompViewModel(CanZeApplication.container.observeCompartmentTemperatures) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.HeatmapBatcomp.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernHeatmapBatcompScreen(state, rememberDebugText())
    }
}

/**
 * The 12 compartments in 4 rows of 3 tiles filling the screen: the compartment number and its
 * temperature, coloured as the voltage heatmap but warmer than the mean towards orange and colder
 * towards blue. Then the debug line.
 */
@Composable
fun ModernHeatmapBatcompScreen(state: HeatmapBatcompState, debugText: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val spread = state.cells.maxOfOrNull { abs(it.delta) }?.coerceAtLeast(1) ?: 1
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
    ) {
        Text(
            stringResource(R.string.label_Temperatures),
            Modifier.padding(bottom = TITLE_BOTTOM),
            style = ModernTheme.type.cardTitle,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            state.cells.chunked(COLUMNS).forEachIndexed { row, rowCells ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(GAP),
                ) {
                    rowCells.forEachIndexed { column, cell ->
                        // warmer is orange (the low end of the voltage colours), colder is blue
                        CompartmentTile(
                            row * COLUMNS + column + 1,
                            cell,
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(ModernShapeTokens.medium)
                                .background(heatColor(-cell.delta, spread, scheme.outline)),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(GAP))
        DebugLine(debugText)
    }
}

/** One compartment: its [number] in the corner, the temperature in the middle. */
@Composable
private fun CompartmentTile(number: Int, cell: HeatCell, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier) {
        Text(
            number.toString(),
            Modifier
                .align(Alignment.TopStart)
                .padding(TILE_PADDING),
            style = ModernTheme.type.label,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            cell.text,
            Modifier.align(Alignment.Center),
            style = ModernTheme.type.valueLarge,
            color = scheme.onSurface,
            maxLines = 1,
        )
    }
}

private const val COLUMNS = 3
private val GAP = 8.dp
private val TILE_PADDING = 8.dp
private val TITLE_BOTTOM = 8.dp
private val SCREEN_VERTICAL = 12.dp

@PreviewAll
@Composable
private fun ModernHeatmapBatcompScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernHeatmapBatcompScreen(
            state = HeatmapBatcompViewModel.cells(listOf(15.0, 16.0, 17.0, 15.0, 14.0, 15.0, 16.0, 15.0, 15.0, 13.0, 15.0, 15.0)),
            debugText = "#Debug",
        )
    }
}
