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
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.WidgetSpec

/** The dash (was `DashActivity`). It has no debug line. */
@Composable
fun DashRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashViewModel = viewModel { DashViewModel(CanZeApplication.container.observeDash) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.Dash.title, onBack, onBluetoothClick, modifier) {
        DashScreen(state)
    }
}

/** One tacho of the dash: field, title (literal in the XML) and scale. */
private data class DashTacho(val sid: String, val text: String, val min: String, val max: String, val major: String, val minor: String)

/** The tachos from left to right. */
private val TACHOS = listOf(
    DashTacho(ObserveDashUseCase.POWER, "Power (kWh)", min = "-30", max = "70", major = "10", minor = "5"),
    DashTacho(ObserveDashUseCase.RANGE_DELTA, "Delta (km)", min = "-20", max = "20", major = "5", minor = "1"),
    DashTacho(ObserveDashUseCase.SPEED, "Speed (km/h)", min = "0", max = "140", major = "10", minor = "5"),
    DashTacho(ObserveDashUseCase.CONSUMPTION, "Consumption (kWh/100km)", min = "-10", max = "70", major = "10", minor = "5"),
)

/**
 * `activity_dash.xml` 1:1: the wheel torque bar (its value text stays "Nm", the activity never
 * set it), then four tachos filling the rest of the screen, 4dp around each.
 *
 * [pollFields] false draws the widgets without registering their fields (screenshot tests).
 */
@Composable
fun DashScreen(state: DashState, modifier: Modifier = Modifier, pollFields: Boolean = true) {
    Column(modifier.fillMaxSize()) {
        TorqueBar(
            brakeTorque = state.brakeTorque,
            // DashActivity looked this bar up under a wrong id: it stays empty
            maxBrakeTorque = 0,
            accelTorque = state.accelTorque,
            torqueText = stringResource(R.string.unit_Nm),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            TACHOS.forEach { tacho ->
                Tacho(
                    tacho,
                    pollFields,
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun Tacho(tacho: DashTacho, pollFields: Boolean, modifier: Modifier = Modifier) {
    LegacyWidget(
        WidgetSpec(
            widget = "Tacho", fieldSID = if (pollFields) tacho.sid else null, text = tacho.text,
            axisMinY = tacho.min, axisMaxY = tacho.max, majorTicks = tacho.major, minorTicks = tacho.minor,
            backgroundColor = BACKGROUND, foregroundColor = FOREGROUND, intermediateColor = FOREGROUND,
        ),
        modifier.padding(CanzeTheme.spacing.small),
    )
}

private const val FOREGROUND = "?android:attr/colorForeground"
private const val BACKGROUND = "?android:attr/colorBackground"

@PreviewAll
@Composable
private fun DashScreenPreview() = CanzePreview {
    DashScreen(DashState(brakeTorque = PREVIEW_BRAKE, accelTorque = PREVIEW_ACCEL), pollFields = false)
}

private const val PREVIEW_BRAKE = 300
private const val PREVIEW_ACCEL = 900
