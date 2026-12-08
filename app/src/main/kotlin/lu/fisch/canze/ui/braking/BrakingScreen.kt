package lu.fisch.canze.ui.braking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.braking.BrakingTorques
import lu.fisch.canze.ui.components.BarStyle
import lu.fisch.canze.ui.components.CanzeProgressBar
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The braking screen (was `BrakingActivity`). */
@Composable
fun BrakingRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BrakingViewModel = viewModel { BrakingViewModel(CanZeApplication.container.observeBraking) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.Braking.title, onBack, onBluetoothClick, modifier) {
        BrakingScreen(state, rememberDebugText())
    }
}

/**
 * `activity_braking.xml` 1:1: requested torque with the potential resistive torque under it,
 * electrical and friction torque, the info text, the debug line.
 */
@Composable
fun BrakingScreen(state: BrakingState, debugText: String, modifier: Modifier = Modifier) {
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
            ViewText(stringResource(R.string.label_driver_torque_request), Modifier.padding(top = spacing.medium))
            TorqueBarWithText(state.request, BarStyle.CANZE)
            CanzeProgressBar(
                state.maxBrakeProgress,
                BrakingViewModel.MAX,
                BarStyle.DECEL_AIM_RIGHT,
                Modifier.padding(top = spacing.tiny),
                height = CanzeTheme.dimens.progressBarThinHeight - spacing.tiny,
            )
            ViewText(stringResource(R.string.label_ElecBrakeWheelsTorqueApplied), Modifier.padding(top = spacing.medium))
            TorqueBarWithText(state.electrical, BarStyle.GREEN)
            ViewText(stringResource(R.string.label_diff_friction_torque), Modifier.padding(top = spacing.medium))
            TorqueBarWithText(state.friction, BarStyle.RED)
            ViewText(
                stringResource(R.string.help_AllTorques),
                Modifier
                    .padding(top = spacing.extraLarge)
                    .background(CanzeTheme.colors.button),
            )
        }
        DebugLine(debugText)
    }
}

/** A `RelativeLayout` with a progress bar and its value centred on it. */
@Composable
private fun TorqueBarWithText(bar: TorqueBar, style: BarStyle, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        CanzeProgressBar(bar.progress, BrakingViewModel.MAX, style)
        ViewText(bar.text?.let { it + stringResource(R.string.unit_Nm) } ?: stringResource(R.string.default_ZeroNm))
    }
}

@PreviewAll
@Composable
private fun BrakingScreenPreview() = CanzePreview {
    BrakingScreen(
        state = BrakingViewModel.stateOf(BrakingTorques(potentialResistive = -900.0, friction = 150.0, electrical = 600.0)),
        debugText = "#Debug",
    )
}
