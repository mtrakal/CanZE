package lu.fisch.canze.ui.consumption

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.ui.components.BarStyle
import lu.fisch.canze.ui.components.CanzeProgressBar
import lu.fisch.canze.ui.components.CanzeWidget
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.TorqueBar
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The consumption screen (was `ConsumptionActivity`). */
@Composable
fun ConsumptionRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ConsumptionViewModel = viewModel {
        val container = CanZeApplication.container
        ConsumptionViewModel(container.observeConsumption, container.currentCar(), container.milesMode(), dispatchers = container.dispatchers)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val layout = ConsumptionLayout.of(window.width, window.height, density.density * density.fontScale, state.milesMode)
    ConnectionScaffold(Screen.Consumption.title, onBack, onBluetoothClick, modifier) {
        ConsumptionScreen(state, layout, rememberDebugText())
    }
}

/**
 * `activity_consumption.xml` / `_mi` / `_dash` 1:1 ([layout]): the framed torque and instant
 * consumption bars, the power, speed and (not on a Ph2, not on a dash display) range time plots
 * and the debug line. The dash layout has no consumption bar, no range plot and no debug line.
 *
 * [pollFields] false draws the widgets without registering their fields (screenshot tests).
 */
@Composable
fun ConsumptionScreen(
    state: ConsumptionState,
    layout: ConsumptionLayout,
    debugText: String,
    modifier: Modifier = Modifier,
    pollFields: Boolean = true,
) {
    val spacing = CanzeTheme.spacing
    Column(
        modifier
            .fillMaxSize()
            .padding(spacing.screen),
    ) {
        BarsBox(state, showConsumption = layout != ConsumptionLayout.DASH, layout, Modifier.fillMaxWidth())
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            val showRange = layout != ConsumptionLayout.DASH && state.showRangePlot
            CanzeWidget(
                powerPlotSpec(layout, pollFields),
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = spacing.widget),
            )
            CanzeWidget(
                speedPlotSpec(layout, pollFields),
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = spacing.widget),
            )
            if (showRange) {
                CanzeWidget(
                    rangePlotSpec(layout, pollFields),
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = spacing.widget),
                )
            }
        }
        if (layout != ConsumptionLayout.DASH) DebugLine(debugText)
    }
}

/** The bars in a 1dp frame (`@drawable/border`): wheel torque, then the instant consumption. */
@Composable
private fun BarsBox(state: ConsumptionState, showConsumption: Boolean, layout: ConsumptionLayout, modifier: Modifier = Modifier) {
    val colors = CanzeTheme.colors
    val spacing = CanzeTheme.spacing
    Column(
        modifier
            .background(colors.background)
            .border(CanzeTheme.dimens.widgetBorder, colors.widgetForeground),
    ) {
        TorqueBar(
            brakeTorque = state.brakeTorque,
            maxBrakeTorque = state.maxBrakeTorque,
            accelTorque = state.accelTorque,
            torqueText = state.wheelTorque?.let { "$it ${ConsumptionViewModel.TORQUE_UNIT}" } ?: stringResource(R.string.unit_Nm),
        )
        if (showConsumption) {
            InstantConsumptionBar(
                state,
                max = if (layout == ConsumptionLayout.MILES) CONSUMPTION_MAX_MILES else CONSUMPTION_MAX,
                Modifier
                    .fillMaxWidth()
                    .padding(start = spacing.widget, end = spacing.widget, bottom = spacing.widget),
            )
        }
    }
}

/** Regeneration growing to the left, consumption to the right; "Instant Consumption" and the value over them. */
@Composable
private fun InstantConsumptionBar(state: ConsumptionState, max: Int, modifier: Modifier = Modifier) {
    val spacing = CanzeTheme.spacing
    // the texts are aligned to the bar: as high as the bar, a 20sp line is cut at its bottom
    Box(
        modifier
            .height(CanzeTheme.dimens.progressBarHeight)
            .clipToBounds(),
    ) {
        Row(Modifier.fillMaxWidth()) {
            CanzeProgressBar(state.consumptionNegative, max, BarStyle.DECEL, Modifier.weight(1f))
            CanzeProgressBar(state.consumptionPositive, max, BarStyle.ACCEL, Modifier.weight(1f))
        }
        ViewText(
            stringResource(R.string.label_InstantConsumption),
            Modifier.padding(start = spacing.small),
        )
        ViewText(
            instantConsumptionText(state.instantConsumption),
            Modifier
                .align(Alignment.TopEnd)
                .padding(end = spacing.small),
            style = CanzeTheme.text.large.copy(fontWeight = FontWeight.Bold),
        )
    }
}

@Composable
@ReadOnlyComposable
private fun instantConsumptionText(text: InstantConsumptionText): String = when (text) {
    InstantConsumptionText.Initial -> stringResource(R.string.label_kWh100km)

    InstantConsumptionText.None -> stringResource(R.string.default_Dash)

    is InstantConsumptionText.PerDistance -> "${text.value} ${text.unit}"

    is InstantConsumptionText.DistancePerEnergy ->
        String.format(LocalConfiguration.current.locales[0], "%.2f %s", text.value, stringResource(R.string.unit_ConsumptionMiAlt))
}

/** `android:max` of the instant consumption bars (kWh/100 km; 100 mi in the miles layout). */
private const val CONSUMPTION_MAX = 150
private const val CONSUMPTION_MAX_MILES = 240

private const val PREVIEW_TORQUE = 600
private const val PREVIEW_CONSUMPTION = 18

@PreviewAll
@Composable
private fun ConsumptionScreenPreview() = CanzePreview {
    ConsumptionScreen(
        state = ConsumptionState(
            car = Car.ZOE_R90,
            milesMode = false,
            accelTorque = PREVIEW_TORQUE,
            wheelTorque = PREVIEW_TORQUE,
            consumptionPositive = PREVIEW_CONSUMPTION,
            instantConsumption = InstantConsumptionText.PerDistance(PREVIEW_CONSUMPTION, ConsumptionViewModel.CONSUMPTION_UNIT),
        ),
        layout = ConsumptionLayout.STANDARD,
        debugText = "#Debug",
        pollFields = false,
    )
}
