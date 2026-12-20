package lu.fisch.canze.ui.research

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.Flow
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.domain.research.ResearchField
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The research screen (was `ResearchActivity`); it closes itself when there is no usable `_Research.csv`. */
@Composable
fun ResearchRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ResearchViewModel = viewModel {
        val container = CanZeApplication.container
        ResearchViewModel(container.researchUseCase(), container.backgroundScope, container.dispatchers)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ResearchEffects(viewModel.effects, onBack)
    ConnectionScaffold(Screen.Research.title, onBack, onBluetoothClick, modifier) {
        ResearchScreen(state, rememberDebugText())
    }
}

/** Closes the screen when there is nothing to show (both styles). */
@Composable
internal fun ResearchEffects(effects: Flow<ResearchEffect>, onClose: () -> Unit) {
    val close by rememberUpdatedState(onClose)
    LaunchedEffect(effects) {
        effects.collect { effect ->
            when (effect) {
                ResearchEffect.Close -> close()
            }
        }
    }
}

/** `activity_research.xml` 1:1: 20 rows of label (70 %) and value (30 %, right aligned), the debug line. */
@Composable
fun ResearchScreen(state: ResearchState, debugText: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .padding(CanzeTheme.spacing.screen),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            state.rows.forEach { row -> ResearchRowLine(row, Modifier.fillMaxWidth()) }
        }
        DebugLine(debugText)
    }
}

@Composable
private fun ResearchRowLine(row: ResearchRow, modifier: Modifier = Modifier) {
    Row(modifier) {
        ViewText(row.label, Modifier.weight(LABEL_WEIGHT))
        ViewText(row.value, Modifier.weight(VALUE_WEIGHT), textAlign = TextAlign.End)
    }
}

/** `layout_weight` of the label and the value column. */
private const val LABEL_WEIGHT = 0.7f
private const val VALUE_WEIGHT = 0.3f

@PreviewAll
@Composable
private fun ResearchScreenPreview() = CanzePreview {
    ResearchScreen(
        state = ResearchViewModel.stateOf(ResearchScreenSamples.fields, ResearchScreenSamples.values),
        debugText = "7ec.623206.24",
    )
}

/** Sample research fields for the preview and the screenshot test. */
internal object ResearchScreenSamples {
    val fields = listOf(
        ResearchField("7ec.623206.24", "Odometer (km)", 0, false),
        ResearchField("7bb.6103.192", "Real SOC (%)", 2, false),
        ResearchField("7ec.622003.24", "Speed (km/h)", 1, false),
        ResearchField("7ec.62f190.24", "VIN ()", 0, true),
    )
    val values = mapOf("7ec.623206.24" to "12345", "7bb.6103.192" to "78,50", "7ec.62f190.24" to "VF1AG000000000000")
}
