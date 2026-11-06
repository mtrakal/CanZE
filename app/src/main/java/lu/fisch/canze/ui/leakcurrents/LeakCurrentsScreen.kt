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
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.LegacyWidget
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.widgets.WidgetSpec

/** The leak currents of the charger (was `LeakCurrentsActivity`). */
@Composable
fun LeakCurrentsRoute(onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    val container = CanZeApplication.container
    val viewModel = viewModel { LeakCurrentsViewModel(container.observeLeakCurrents) }
    // collected so the fields are polled (and the BCB kept awake) while the screen is visible
    viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.LeakCurrents.title, onBack, onBluetoothClick) {
        LeakCurrentsScreen(rememberDebugText())
    }
}

/**
 * `activity_leak_currents.xml` 1:1: four time plots (DC, LF, HF, EHF leak current) and the debug
 * line. The widgets have no intervals: their fields are polled at the frame rate.
 *
 * [pollFields] false draws the widgets without registering their fields (screenshot tests).
 */
@Composable
fun LeakCurrentsScreen(debugText: String, pollFields: Boolean = true) {
    val spacing = CanzeTheme.spacing

    @Composable
    fun Plot(sid: String, @StringRes title: Int, max: String, major: String, minor: String, gap: Boolean, modifier: Modifier) = LegacyWidget(
        WidgetSpec(
            widget = "Timeplot", fieldSID = if (pollFields) sid else null, text = stringResource(title),
            axisMinY = "0", axisMaxY = max, majorTicks = major, minorTicks = minor,
            backgroundColor = "?android:attr/colorBackground", foregroundColor = "?android:attr/colorForeground",
        ),
        modifier.fillMaxWidth().then(if (gap) Modifier.padding(top = spacing.widget) else Modifier),
    )

    Column(Modifier.fillMaxSize().padding(spacing.screen)) {
        Column(Modifier.fillMaxWidth().weight(1f)) {
            Plot(ObserveLeakCurrentsUseCase.DC, R.string.label_LeakCurrentDc, "5", "1", "1", false, Modifier.weight(1f))
            Plot(ObserveLeakCurrentsUseCase.LOW_FREQUENCY, R.string.label_LeakCurrentLf, "10", "1", "1", true, Modifier.weight(1f))
            Plot(ObserveLeakCurrentsUseCase.HIGH_FREQUENCY, R.string.label_LeakCurrentHf, "500", "100", "25", true, Modifier.weight(1f))
            Plot(ObserveLeakCurrentsUseCase.EXTRA_HIGH_FREQUENCY, R.string.label_LeakCurrentEhf, "200", "50", "10", true, Modifier.weight(1f))
        }
        DebugLine(debugText)
    }
}
