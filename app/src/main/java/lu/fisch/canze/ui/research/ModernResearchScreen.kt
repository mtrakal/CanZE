package lu.fisch.canze.ui.research

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.modern.ValueTile
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern research screen: the same [ResearchViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernResearchRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ResearchViewModel = viewModel {
        val container = CanZeApplication.container
        ResearchViewModel(container.researchUseCase(), container.backgroundScope, container.io)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ResearchEffects(viewModel.effects, onBack)
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.Research.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernResearchScreen(state, rememberDebugText())
    }
}

/** The fields of the research file as tiles, two in a row (rows without a field left out), and the debug line. */
@Composable
fun ModernResearchScreen(state: ResearchState, debugText: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL)) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            state.rows.filter { it.label.isNotEmpty() }.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                    pair.forEach { row -> ValueTile(row.label, row.value.ifEmpty { DASH }, Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        DebugLine(debugText)
    }
}

private const val DASH = "-"
private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp

@PreviewAll
@Composable
private fun ModernResearchScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernResearchScreen(ResearchViewModel.stateOf(ResearchScreenSamples.fields, ResearchScreenSamples.values), debugText = "7ec.623206.24")
    }
}
