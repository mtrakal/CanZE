package lu.fisch.canze.ui.dash

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.dash.ObserveDashUseCase
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.LegacyWidget
import lu.fisch.canze.ui.components.TorqueBar
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.widgets.WidgetSpec

/** The dash (was `DashActivity`). It has no debug line. */
@Composable
fun DashRoute(onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    val container = CanZeApplication.container
    val viewModel = viewModel { DashViewModel(container.observeDash) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.Dash.title, onBack, onBluetoothClick) {
        DashScreen(state)
    }
}

/**
 * `activity_dash.xml` 1:1: the wheel torque bar (its value text stays "Nm", the activity never
 * set it), then four tachos filling the rest of the screen, 4dp around each.
 *
 * [pollFields] false draws the widgets without registering their fields (screenshot tests).
 */
@Composable
fun DashScreen(state: DashState, pollFields: Boolean = true) {
    val spacing = CanzeTheme.spacing

    @Composable
    fun Tacho(sid: String, text: String, min: String, max: String, major: String, minor: String, modifier: Modifier) = LegacyWidget(
        WidgetSpec(
            widget = "Tacho", fieldSID = if (pollFields) sid else null, text = text,
            axisMinY = min, axisMaxY = max, majorTicks = major, minorTicks = minor,
            backgroundColor = BACKGROUND, foregroundColor = FOREGROUND, intermediateColor = FOREGROUND,
        ),
        modifier.fillMaxHeight().padding(spacing.small),
    )

    Column(Modifier.fillMaxSize()) {
        TorqueBar(
            brakeTorque = state.brakeTorque,
            maxBrakeTorque = 0,
            accelTorque = state.accelTorque,
            torqueText = stringResource(R.string.unit_Nm),
            brakeTorqueMax = DashState.BRAKE_TORQUE_MAX,
            accelTorqueMax = DashState.ACCEL_TORQUE_MAX,
        )
        Row(Modifier.fillMaxWidth().weight(1f)) {
            Tacho(ObserveDashUseCase.POWER, "Power (kWh)", "-30", "70", "10", "5", Modifier.weight(1f))
            Tacho(ObserveDashUseCase.RANGE_DELTA, "Delta (km)", "-20", "20", "5", "1", Modifier.weight(1f))
            Tacho(ObserveDashUseCase.SPEED, "Speed (km/h)", "0", "140", "10", "5", Modifier.weight(1f))
            Tacho(ObserveDashUseCase.CONSUMPTION, "Consumption (kWh/100km)", "-10", "70", "10", "5", Modifier.weight(1f))
        }
    }
}

private const val FOREGROUND = "?android:attr/colorForeground"
private const val BACKGROUND = "?android:attr/colorBackground"
