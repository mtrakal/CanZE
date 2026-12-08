package lu.fisch.canze.ui.dash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.dash.DashValues
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.driving.BarCard
import lu.fisch.canze.ui.driving.TorqueBars
import lu.fisch.canze.ui.modern.ArcGauge
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.DataColors
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern dash: the same [DashViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernDashRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashViewModel = viewModel { DashViewModel(CanZeApplication.container.observeDash) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.Dash.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernDashScreen(state)
    }
}

/**
 * The wheel torque bars (with the maximum braking torque the classic dash never filled) and the
 * four tachos of the classic dash as round gauges, two in a row, on their classic scales.
 */
@Composable
fun ModernDashScreen(state: DashState, modifier: Modifier = Modifier) {
    val values = state.values
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        val torque = if (values == null) DASH else "${state.accelTorque - state.brakeTorque} ${stringResource(R.string.unit_Nm)}"
        BarCard(stringResource(R.string.label_wheel_torque), torque) {
            TorqueBars(state.brakeTorque, maxBrake(values), state.accelTorque)
        }
        DashGauges(values)
    }
}

/** The four tachos of the classic dash, two in a row. */
@Composable
private fun DashGauges(values: DashValues?) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            ArcGauge(
                stringResource(R.string.consumption_legend_power),
                values?.power,
                oneDecimal(values?.power),
                min = -30.0,
                max = 70.0,
                color = scheme.primary,
                modifier = Modifier.weight(1f),
                unit = "kW",
                negativeColor = DataColors.energyIn,
            )
            ArcGauge(
                stringResource(R.string.consumption_legend_delta),
                values?.rangeDelta,
                oneDecimal(values?.rangeDelta),
                min = -20.0,
                max = 20.0,
                color = DataColors.energyIn,
                modifier = Modifier.weight(1f),
                unit = "km",
                negativeColor = DataColors.warning,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            ArcGauge(
                stringResource(R.string.consumption_legend_speed),
                values?.speed,
                oneDecimal(values?.speed),
                min = 0.0,
                max = 140.0,
                color = scheme.primary,
                modifier = Modifier.weight(1f),
                unit = "km/h",
            )
            ArcGauge(
                stringResource(R.string.consumption_legend_consumption),
                values?.consumption,
                oneDecimal(values?.consumption),
                min = -10.0,
                max = 70.0,
                color = DataColors.consumption,
                modifier = Modifier.weight(1f),
                unit = "kWh/100km",
                negativeColor = DataColors.energyIn,
            )
        }
    }
}

/** The thin aim bar: the most the motor could brake, as the consumption screen shows it (10 when implausible). */
private fun maxBrake(values: DashValues?): Int {
    val potential = values?.potentialResistiveTorque?.takeIf { it.isFinite() } ?: return 0
    val torque = -potential.toInt()
    return if (torque < MAX_BRAKE_LIMIT) torque else MAX_BRAKE_FALLBACK
}

private fun oneDecimal(value: Double?): String = value?.takeIf { it.isFinite() }?.let { String.format(Locale.getDefault(), "%.1f", it) } ?: DASH

private const val DASH = "-"
private const val MAX_BRAKE_LIMIT = 2047
private const val MAX_BRAKE_FALLBACK = 10
private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp

@PreviewAll
@Composable
private fun ModernDashScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernDashScreen(
            DashState(
                brakeTorque = 0,
                accelTorque = 700,
                values = DashValues(700.0, 0.0, -900.0, power = 24.0, rangeDelta = -3.5, speed = 92.0, consumption = 26.1),
            ),
        )
    }
}
