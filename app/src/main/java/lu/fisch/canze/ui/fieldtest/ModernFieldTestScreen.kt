package lu.fisch.canze.ui.fieldtest

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.abs
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern field test: the same [FieldTestViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernFieldTestRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FieldTestViewModel = viewModel {
        FieldTestViewModel(CanZeApplication.container.observeFieldTest, CarInfo.REDUCTION)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.FieldTest.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernFieldTestScreen(state, rememberDebugText())
    }
}

/** One card per field: its text and a bar from the middle (-2048 to 2048), and the debug line. */
@Composable
fun ModernFieldTestScreen(state: FieldTestState, debugText: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL)) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            state.lines.forEach { line ->
                Column(
                    Modifier.fillMaxWidth().clip(ModernShapeTokens.card).background(scheme.surfaceContainer).padding(CARD_PADDING),
                    verticalArrangement = Arrangement.spacedBy(GAP),
                ) {
                    Text(line.text.trim().ifEmpty { DASH }, style = ModernTheme.type.body, color = scheme.onSurface)
                    CentreBar(line.progress)
                }
            }
        }
        DebugLine(debugText)
    }
}

/** A track with a bar from its middle: to the right for positive values, to the left for negative ones. */
@Composable
private fun CentreBar(progress: Int) {
    val scheme = MaterialTheme.colorScheme
    val fraction = (progress.toFloat() / FieldTestViewModel.MAX).coerceIn(-1f, 1f)
    Row(Modifier.fillMaxWidth().height(BAR_HEIGHT).clip(ModernShapeTokens.full).background(scheme.outlineVariant)) {
        // left half: the negative bar against the middle
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (fraction < 0f) Box(Modifier.align(Alignment.CenterEnd).fillMaxWidth(abs(fraction)).fillMaxHeight().background(scheme.tertiary))
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (fraction > 0f) Box(Modifier.align(Alignment.CenterStart).fillMaxWidth(fraction).fillMaxHeight().background(scheme.primary))
        }
    }
}

private const val DASH = "-"
private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val CARD_PADDING = 12.dp
private val BAR_HEIGHT = 8.dp

@PreviewAll
@Composable
private fun ModernFieldTestScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernFieldTestScreen(
            FieldTestState(listOf(FieldTestLine("PEBTorque:120N·m\n", 1118), FieldTestLine("Accelerator pedal position:35-\n", -745))),
            debugText = "#Debug",
        )
    }
}
