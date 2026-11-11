package lu.fisch.canze.ui.braking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.braking.BrakingTorques
import lu.fisch.canze.ui.components.BarStyle
import lu.fisch.canze.ui.components.CanzeProgressBar
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.driving.BarCard
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern braking screen: the same [BrakingViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernBrakingRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BrakingViewModel = viewModel { BrakingViewModel(CanZeApplication.container.observeBraking) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.Braking.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernBrakingScreen(state, rememberDebugText())
    }
}

/**
 * The classic content in bar cards: the driver torque request with the potential resistive torque
 * (the thin aim bar) under it, the electrical and the friction torque, the info text and the debug line.
 */
@Composable
fun ModernBrakingScreen(state: BrakingState, debugText: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            BarCard(stringResource(R.string.label_driver_torque_request), torque(state.request)) {
                CanzeProgressBar(state.request.progress, BrakingViewModel.MAX, BarStyle.CANZE, height = BAR_HEIGHT)
                CanzeProgressBar(
                    state.maxBrakeProgress,
                    BrakingViewModel.MAX,
                    BarStyle.DECEL_AIM_RIGHT,
                    Modifier.padding(top = AIM_GAP),
                    height = AIM_HEIGHT,
                )
            }
            BarCard(stringResource(R.string.label_ElecBrakeWheelsTorqueApplied), torque(state.electrical)) {
                CanzeProgressBar(state.electrical.progress, BrakingViewModel.MAX, BarStyle.GREEN, height = BAR_HEIGHT)
            }
            BarCard(stringResource(R.string.label_diff_friction_torque), torque(state.friction)) {
                CanzeProgressBar(state.friction.progress, BrakingViewModel.MAX, BarStyle.RED, height = BAR_HEIGHT)
            }
            Text(
                stringResource(R.string.help_AllTorques),
                Modifier
                    .fillMaxWidth()
                    .clip(ModernShapeTokens.card)
                    .background(scheme.surfaceContainerLow)
                    .padding(INFO_PADDING),
                style = ModernTheme.type.label,
                color = scheme.onSurfaceVariant,
            )
        }
        DebugLine(debugText)
    }
}

/** "600 Nm"; "0 Nm" before the first value, as the classic layout. */
private fun torque(bar: TorqueBar): String = "${bar.text ?: "0"} Nm"

private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val BAR_HEIGHT = 12.dp
private val AIM_HEIGHT = 4.dp
private val AIM_GAP = 4.dp
private val INFO_PADDING = 12.dp

@PreviewAll
@Composable
private fun ModernBrakingScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernBrakingScreen(
            state = BrakingViewModel.stateOf(BrakingTorques(potentialResistive = -900.0, friction = 150.0, electrical = 600.0)),
            debugText = "#Debug",
        )
    }
}
