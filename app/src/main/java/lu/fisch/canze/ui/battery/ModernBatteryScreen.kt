package lu.fisch.canze.ui.battery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.domain.battery.BatteryStatus
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.heatmap.CellVoltages
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.heatmap.HeatmapBatcompViewModel
import lu.fisch.canze.ui.heatmap.HeatmapCellvoltageState
import lu.fisch.canze.ui.heatmap.HeatmapCellvoltageViewModel
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * The modern battery screen (canvas export 3.3): the same [BatteryViewModel] as the classic one,
 * inside [ModernTheme]. [onOpen] opens the voltage or the temperature heatmap from their cards.
 */
@Composable
fun ModernBatteryRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    onOpen: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BatteryViewModel = viewModel {
        val container = CanZeApplication.container
        BatteryViewModel(container.observeBattery, container.currentCar(), history = container.storedHistory)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is BatteryEffect.OpenUri -> uriHandler.openUri(effect.url)
            }
        }
    }
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.Battery.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernBatteryScreen(state, viewModel::onIntent, onOpen, rememberDebugText())
    }
}

/**
 * State of health and state of charge, the cell voltages as a small heatmap with lowest, difference
 * and highest, the module temperatures, the SOC plot of the last 30 minutes, the Q & A link, the
 * serial and the debug line. Fits a phone without scrolling; scrolls with large fonts.
 */
@Composable
fun ModernBatteryScreen(
    state: BatteryState,
    onIntent: (BatteryIntent) -> Unit,
    onOpen: (Screen) -> Unit,
    debugText: String,
    modifier: Modifier = Modifier,
) {
    val status = state.status
    val cells = remember(state.car, status) { cellState(state.car, status) }
    val temperatures = remember(status) { status?.let { HeatmapBatcompViewModel.cells(it.moduleTemperatures).cells }.orEmpty() }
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
                .testTag(BATTERY_SCROLL_TAG),
            verticalArrangement = Arrangement.spacedBy(SCREEN_GAP),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SCREEN_GAP)) {
                HealthCard(status?.stateOfHealth ?: Double.NaN, Modifier.width(HEALTH_WIDTH))
                ChargeCard(status, Modifier.weight(1f))
            }
            CellCard(cells) { onOpen(Screen.HeatmapCellvoltage) }
            TemperatureCard(temperatures) { onOpen(Screen.HeatmapBatcomp) }
            SocPlotCard(state.socHistory)
            QaLink { onIntent(BatteryIntent.OpenLink(it)) }
            if (state.serial.isNotEmpty()) {
                Text(
                    state.serial,
                    Modifier.fillMaxWidth(),
                    style = ModernTheme.type.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        DebugLine(debugText)
    }
}

/** The cells of [status] as the voltage heatmap state (no balancing flags here); empty cells before values. */
internal fun cellState(car: Car, status: BatteryStatus?): HeatmapCellvoltageState {
    val start = HeatmapCellvoltageState(car)
    val voltages = status?.cellVoltages?.takeIf { it.size == start.cells.size } ?: return start
    return HeatmapCellvoltageViewModel.next(start, CellVoltages(voltages, List(voltages.size) { false }))
}

internal const val BATTERY_SCROLL_TAG = "batteryScroll"
private val SCREEN_GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val HEALTH_WIDTH = 132.dp

@PreviewAll
@Composable
private fun ModernBatteryScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernBatteryScreen(
            state = BatteryState(
                car = Car.ZOE_R90,
                serial = "Serial: 2B3C",
                status = BatteryStatus(
                    stateOfHealth = 91.0,
                    realStateOfCharge = 76.0,
                    userStateOfCharge = 72.0,
                    cellVoltages = List(96) { 3.842 + (it * 7 % 19) * 0.001 },
                    moduleTemperatures = List(12) { 24.0 + it % 3 },
                ),
                socHistory = (0..30).map { SocSample(it * 60_000L, 70.0 + it * 0.2, 66.0 + it * 0.2) },
            ),
            onIntent = {},
            onOpen = {},
            debugText = "#Debug",
        )
    }
}
