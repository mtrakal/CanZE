package lu.fisch.canze.ui.leakcurrents

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.leakcurrents.ObserveLeakCurrentsUseCase
import lu.fisch.canze.ui.components.CanzeWidget
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.WidgetSpec

/** The leak currents of the charger (was `LeakCurrentsActivity`). */
@Composable
fun LeakCurrentsRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LeakCurrentsViewModel =
        viewModel { LeakCurrentsViewModel(CanZeApplication.container.observeLeakCurrents, dispatchers = CanZeApplication.container.dispatchers) },
) {
    // collected so the fields are polled (and the BCB kept awake) while the screen is visible
    viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.LeakCurrents.title, onBack, onBluetoothClick, modifier) {
        LeakCurrentsScreen(rememberDebugText())
    }
}

/** One time plot of the screen: its field, title and Y axis (`custom:axisMaxY`, ticks). */
private data class LeakPlot(val sid: String, @StringRes val title: Int, val max: String, val major: String, val minor: String)

/** The four plots from top to bottom. */
private val PLOTS = listOf(
    LeakPlot(ObserveLeakCurrentsUseCase.DC, R.string.label_LeakCurrentDc, max = "5", major = "1", minor = "1"),
    LeakPlot(ObserveLeakCurrentsUseCase.LOW_FREQUENCY, R.string.label_LeakCurrentLf, max = "10", major = "1", minor = "1"),
    LeakPlot(ObserveLeakCurrentsUseCase.HIGH_FREQUENCY, R.string.label_LeakCurrentHf, max = "500", major = "100", minor = "25"),
    LeakPlot(ObserveLeakCurrentsUseCase.EXTRA_HIGH_FREQUENCY, R.string.label_LeakCurrentEhf, max = "200", major = "50", minor = "10"),
)

/**
 * `activity_leak_currents.xml` 1:1: four time plots (DC, LF, HF, EHF leak current), 8dp apart,
 * and the debug line. The widgets have no intervals: their fields are polled at the frame rate.
 *
 * [pollFields] false draws the widgets without registering their fields (screenshot tests).
 */
@Composable
fun LeakCurrentsScreen(debugText: String, modifier: Modifier = Modifier, pollFields: Boolean = true) {
    val spacing = CanzeTheme.spacing
    Column(
        modifier
            .fillMaxSize()
            .padding(spacing.screen),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            PLOTS.forEachIndexed { index, plot ->
                LeakCurrentPlot(
                    plot,
                    pollFields,
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .then(if (index > 0) Modifier.padding(top = spacing.widget) else Modifier),
                )
            }
        }
        DebugLine(debugText)
    }
}

@Composable
private fun LeakCurrentPlot(plot: LeakPlot, pollFields: Boolean, modifier: Modifier = Modifier) {
    CanzeWidget(
        WidgetSpec(
            widget = "Timeplot", fieldSID = if (pollFields) plot.sid else null, text = stringResource(plot.title),
            axisMinY = "0", axisMaxY = plot.max, majorTicks = plot.major, minorTicks = plot.minor,
            backgroundColor = CanzeTheme.colors.widgetBackground, foregroundColor = CanzeTheme.colors.widgetForeground,
        ),
        modifier,
    )
}

@PreviewAll
@Composable
private fun LeakCurrentsScreenPreview() = CanzePreview {
    LeakCurrentsScreen(debugText = "#Debug", pollFields = false)
}
