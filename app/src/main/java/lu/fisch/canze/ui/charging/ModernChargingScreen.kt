package lu.fisch.canze.ui.charging

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.ceil
import kotlin.math.roundToInt
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.modern.PlotAxis
import lu.fisch.canze.ui.modern.PlotSeries
import lu.fisch.canze.ui.modern.TimePlot
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.DataColors
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern charging screen (canvas export 3.4): the same [ChargingViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernChargingRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChargingViewModel = viewModel { ChargingViewModel(CanZeApplication.container.observeCharging) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.Charging.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernChargingScreen(state, rememberDebugText())
    }
}

/**
 * The hero card (charging chip, DC power, usable SOC ring), the charger tiles (offered power, max
 * charge with the alarm colour, range, battery temperature), the DC power of the last 40 minutes,
 * the SOC and health tiles and the debug line. Fits a phone without scrolling; scrolls with large fonts.
 * The car does not send the plug state and the pilot current on this screen, so they are left out.
 */
@Composable
fun ModernChargingScreen(state: ChargingState, debugText: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .testTag(CHARGING_SCROLL_TAG),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            HeroCard(state)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                Tile(stringResource(R.string.label_AvChPwr), state.availableChargingPower, Modifier.weight(1f))
                Tile(stringResource(R.string.label_max_charge), state.maxCharge, Modifier.weight(1f), alarm = state.maxChargeAlarm)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                Tile(stringResource(R.string.label_DISTA), state.range, Modifier.weight(1f), unit = stringResource(R.string.unit_Km))
                Tile(stringResource(R.string.label_HvTemp), state.hvTemperature, Modifier.weight(1f))
            }
            PowerPlotCard(state.powerHistory)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                Tile(stringResource(R.string.label_UserSOC), state.userSoc, Modifier.weight(1f))
                Tile(stringResource(R.string.label_RealSOC), state.realSoc, Modifier.weight(1f))
                Tile(stringResource(R.string.label_SOH), state.stateOfHealth, Modifier.weight(1f))
            }
        }
        DebugLine(debugText)
    }
}

/** Charging chip, DC power (60 sp) and the usable SOC ring on primaryContainer (radius 28). */
@Composable
private fun HeroCard(state: ChargingState) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(ModernShapeTokens.hero)
            .background(scheme.primaryContainer)
            .padding(HERO_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            StateChip(state.charging)
            Spacer(Modifier.height(GAP))
            Text(stringResource(R.string.label_DcPwr), style = ModernTheme.type.label, color = scheme.onPrimaryContainer, maxLines = 1)
            Text(state.dcPower, style = ModernTheme.type.heroValueLarge, color = scheme.onPrimaryContainer, maxLines = 1)
        }
        SocRing(state.userSocPercent)
    }
}

/** "Charging" with a green dot, or "Not charging" with an outline dot. */
@Composable
private fun StateChip(charging: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .clip(ModernShapeTokens.full)
            .background(scheme.surface)
            .padding(horizontal = CHIP_PADDING_H, vertical = CHIP_PADDING_V),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(CHIP_DOT)
                .clip(ModernShapeTokens.full)
                .background(if (charging) DataColors.energyIn else scheme.outline),
        )
        Spacer(Modifier.width(CHIP_GAP))
        Text(
            stringResource(if (charging) R.string.charging_state_on else R.string.charging_state_off),
            style = ModernTheme.type.label,
            color = scheme.onSurface,
            maxLines = 1,
        )
    }
}

/** A 92 dp ring with the usable state of charge in it. */
@Composable
private fun SocRing(percent: Double) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.size(RING_SIZE), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(RING_SIZE)) {
            val stroke = RING_STROKE.toPx()
            val inset = stroke / 2
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(scheme.onPrimaryContainer.copy(alpha = TRACK_ALPHA), 0f, FULL_CIRCLE, false, Offset(inset, inset), arc, style = Stroke(stroke))
            if (percent.isFinite()) {
                val sweep = (percent.coerceIn(0.0, PERCENT) / PERCENT * FULL_CIRCLE).toFloat()
                drawArc(scheme.primary, START_ANGLE, sweep, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        Text(
            if (percent.isFinite()) "${percent.roundToInt()}%" else DASH,
            style = ModernTheme.type.valueChip,
            color = scheme.onPrimaryContainer,
            maxLines = 1,
        )
    }
}

/** A value tile: label (12 sp, two lines) over the value (24 sp); [alarm] puts it on errorContainer. */
@Composable
private fun Tile(label: String, value: String, modifier: Modifier = Modifier, unit: String = "", alarm: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val content = if (alarm) scheme.onErrorContainer else scheme.onSurface
    Column(
        modifier
            .clip(ModernShapeTokens.card)
            .background(if (alarm) scheme.errorContainer else scheme.surfaceContainer)
            .padding(TILE_PADDING),
    ) {
        Text(
            label,
            style = ModernTheme.type.label,
            color = if (alarm) content else scheme.onSurfaceVariant,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row {
            Text(value, Modifier.alignByBaseline(), style = ModernTheme.type.valueChip, color = content, maxLines = 1)
            if (unit.isNotEmpty() && value != DASH) {
                Text(unit, Modifier.alignByBaseline(), style = ModernTheme.type.cardTitle, color = content, maxLines = 1)
            }
        }
    }
}

/** DC power of the last 40 minutes in the energy-in green; the axis grows past 30 kW. */
@Composable
private fun PowerPlotCard(history: List<PowerSample>) {
    val scheme = MaterialTheme.colorScheme
    val minutes = (ChargingViewModel.HISTORY_MS / MINUTE_MS).toInt()
    val ticks = powerTicks(history.maxOfOrNull { it.kw } ?: 0.0)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ModernShapeTokens.card)
            .background(scheme.surfaceContainer)
            .padding(TILE_PADDING),
    ) {
        Text(stringResource(R.string.charging_power_plot), style = ModernTheme.type.cardTitle, color = scheme.onSurface, maxLines = 1)
        Spacer(Modifier.height(TITLE_GAP))
        TimePlot(
            series = listOf(PlotSeries(history.map { it.timeMs to it.kw }, DataColors.energyIn)),
            nowMs = history.lastOrNull()?.timeMs ?: 0L,
            windowMs = ChargingViewModel.HISTORY_MS,
            axis = PlotAxis(0.0, ticks.last(), ticks),
            xLabels = listOf(
                stringResource(R.string.plot_minutes_ago, minutes),
                stringResource(R.string.plot_minutes_ago, minutes / 2),
                stringResource(R.string.plot_now),
            ),
            plotHeight = PLOT_HEIGHT,
        )
    }
}

/** Four ticks from 0: steps of 10 kW up to 30 kW, above that steps of 5 kW multiples so [maxKw] fits. */
internal fun powerTicks(maxKw: Double): List<Double> {
    val step = maxOf(MIN_STEP_KW, ceil(maxKw / STEPS / STEP_ROUND_KW) * STEP_ROUND_KW)
    return (0..STEPS).map { it * step }
}

internal const val CHARGING_SCROLL_TAG = "chargingScroll"
private const val PERCENT = 100.0
private const val FULL_CIRCLE = 360f
private const val START_ANGLE = -90f
private const val TRACK_ALPHA = 0.2f
private const val MINUTE_MS = 60_000L
private const val STEPS = 3
private const val MIN_STEP_KW = 10.0
private const val STEP_ROUND_KW = 5.0
private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val HERO_PADDING = 16.dp
private val TILE_PADDING = 12.dp
private val TITLE_GAP = 6.dp
private val CHIP_PADDING_H = 12.dp
private val CHIP_PADDING_V = 6.dp
private val CHIP_DOT = 8.dp
private val CHIP_GAP = 6.dp
private val RING_SIZE = 92.dp
private val RING_STROKE = 10.dp
private val PLOT_HEIGHT = 120.dp

@PreviewAll
@Composable
private fun ModernChargingScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernChargingScreen(
            state = ChargingState(
                availableChargingPower = "22.0",
                maxCharge = "38.5",
                dcPower = "21.6",
                range = "168",
                userSoc = "64.0",
                realSoc = "68.0",
                stateOfHealth = "91.0",
                hvTemperature = "27.5",
                dcPowerKw = 21.6,
                userSocPercent = 64.0,
                powerHistory = (0..40).map { PowerSample(it * 30_000L, minOf(21.6, it * 1.5)) },
            ),
            debugText = "#Debug",
        )
    }
}
