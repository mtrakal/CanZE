package lu.fisch.canze.ui.fieldtest

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.PlainProgressBar
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The field test screen (was `FieldTestActivity`). */
@Composable
fun FieldTestRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FieldTestViewModel = viewModel {
        FieldTestViewModel(CanZeApplication.container.observeFieldTest, MainActivity.reduction)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.FieldTest.title, onBack, onBluetoothClick, modifier) {
        FieldTestScreen(state, rememberDebugText())
    }
}

/**
 * `activity_fieldtest.xml` 1:1: per field its text and a plain progress bar (-2048…2048), the four
 * unused text lines of the layout, the debug line.
 */
@Composable
fun FieldTestScreen(state: FieldTestState, debugText: String, modifier: Modifier = Modifier) {
    val spacing = CanzeTheme.spacing
    Column(
        modifier
            .fillMaxSize()
            .padding(spacing.screen),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            for (line in state.lines) {
                ViewText(line.text, Modifier.padding(top = spacing.medium))
                PlainProgressBar(line.progress, FieldTestViewModel.MIN, FieldTestViewModel.MAX)
            }
            // tv_test_11 … tv_test_14: empty, only their height counts
            repeat(UNUSED_LINES) {
                ViewText("", Modifier.padding(top = spacing.medium))
            }
        }
        DebugLine(debugText)
    }
}

private const val UNUSED_LINES = 4

@PreviewAll
@Composable
private fun FieldTestScreenPreview() = CanzePreview {
    FieldTestScreen(
        state = FieldTestState(
            listOf(
                FieldTestLine("PEBTorque:120N·m\n", 1118),
                FieldTestLine("Minimum effective torque that can be requested to the electrical motor (EM):-80N.m\n", -745),
                FieldTestLine("Accelerator pedal position:35-\n", 35),
                FieldTestLine(),
            ),
        ),
        debugText = "#Debug",
    )
}
