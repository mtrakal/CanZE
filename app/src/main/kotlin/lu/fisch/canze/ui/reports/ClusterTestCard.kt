package lu.fisch.canze.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import lu.fisch.canze.R
import lu.fisch.canze.domain.reports.ClusterTest
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The cluster self-tests: a button per test (the running one filled) and Stop. */
@Composable
internal fun ClusterTestCard(state: ServiceReportsState, onIntent: (ServiceReportsIntent) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    val enabled = state.supported && state.running == null
    Column(
        modifier.fillMaxWidth().background(scheme.surfaceContainer, ModernShapeTokens.card).padding(ModernTheme.space.l),
        verticalArrangement = Arrangement.spacedBy(ModernTheme.space.xs),
    ) {
        Text(stringResource(R.string.reports_cluster_test_title), style = type.title, color = scheme.onSurface)
        Text(stringResource(R.string.reports_cluster_test_text), style = type.body, color = scheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(ModernTheme.space.xs)) {
            for (test in ClusterTest.entries) {
                val label = stringResource(TEST_LABELS.getValue(test))
                if (state.clusterTest == test) {
                    Button({ onIntent(ServiceReportsIntent.StartTest(test)) }, enabled = enabled) { Text(label) }
                } else {
                    FilledTonalButton({ onIntent(ServiceReportsIntent.StartTest(test)) }, enabled = enabled) { Text(label) }
                }
            }
            OutlinedButton({ onIntent(ServiceReportsIntent.StopTest) }, enabled = enabled && state.clusterTest != null) {
                Text(stringResource(R.string.reports_cluster_test_stop))
            }
        }
        state.clusterTestFailure?.let {
            Text(stringResource(R.string.reports_cluster_test_failed, it), style = type.label, color = scheme.error)
        }
    }
}

private val TEST_LABELS = mapOf(
    ClusterTest.LAMPS to R.string.reports_cluster_test_lamps,
    ClusterTest.BUZZER to R.string.reports_cluster_test_buzzer,
    ClusterTest.DISPLAY to R.string.reports_cluster_test_display,
)

@PreviewAll
@Composable
private fun ClusterTestCardPreview() = CanzePreview {
    ModernTheme { ClusterTestCard(ServiceReportsState(supported = true, clusterTest = ClusterTest.LAMPS), onIntent = {}) }
}
