package lu.fisch.canze.ui.charging

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.modern.ValueTile
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern technical charging screen: the same [ChargingTechViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernChargingTechRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChargingTechViewModel = LocalResources.current.let { resources ->
        viewModel {
            val container = CanZeApplication.container
            val car = container.currentCar()
            ChargingTechViewModel(container.observeChargingTech, car, ChargingTechLists.from(resources, car))
        }
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.ChargingTech.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernChargingTechScreen(state, rememberDebugText())
    }
}

/**
 * The sections of the classic screen (charger, battery, driving, compartments, grid, CCS station on
 * a ZOE phase 2) with their values as tiles, two in a row; the compartments as a grid of
 * temperature and balancing; the three phase values in one tile each. Scrolls.
 */
@Composable
fun ModernChargingTechScreen(state: ChargingTechState, debugText: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL)) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            Section(
                R.string.header_Charging,
                listOf(
                    R.string.label_Plug to state.plug,
                    R.string.label_max_pilot to state.maxPilot,
                    R.string.label_AvChPwr to state.availableChargingPower,
                ),
            )
            Section(
                R.string.header_Battery,
                listOf(
                    R.string.label_UserSOC to state.userSoc,
                    R.string.label_RealSOC to state.realSoc,
                    R.string.label_max_charge to state.maxCharge,
                    R.string.label_AvEner to state.availableEnergy,
                    R.string.label_ETF to state.energyToFull,
                    R.string.label_DcPwr to state.dcPower,
                    R.string.label_Amps to state.current,
                    R.string.label_Volt to state.voltage,
                    R.string.label_SOH to state.stateOfHealth,
                    R.string.label_HKM to state.hvKilometers,
                ),
            )
            Section(R.string.header_DrivingCh, listOf(R.string.label_DISTA to state.range))
            Header(R.string.header_CompTemp)
            CompartmentGrid(state.compartmentTemperatures, state.balancing)
            GridSection(state)
            if (state.showEvse) EvseSection(state.evse)
        }
        DebugLine(debugText)
    }
}

@Composable
private fun Header(@StringRes title: Int) {
    Text(stringResource(title), Modifier.padding(top = HEADER_TOP), style = ModernTheme.type.cardTitle, color = MaterialTheme.colorScheme.primary)
}

/** A header and its values as tiles, two in a row. */
@Composable
private fun Section(@StringRes title: Int, values: List<Pair<Int, String>>) {
    Header(title)
    Tiles(values.map { (label, value) -> stringResource(label) to value })
}

@Composable
private fun Tiles(values: List<Pair<String, String>>) {
    values.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            pair.forEach { (label, value) -> ValueTile(label, value, Modifier.weight(1f)) }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** The 12 compartments in two rows of six: the temperature (°C) over the balancing byte. */
@Composable
private fun CompartmentGrid(temperatures: List<String>, balancing: List<String>) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    val celsius = stringResource(R.string.unit_Celsius).trim()
    temperatures.indices.chunked(COMPARTMENTS_PER_ROW).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
            row.forEach { i ->
                Column(
                    Modifier
                        .weight(1f)
                        .clip(ModernShapeTokens.card)
                        .background(scheme.surfaceContainer)
                        .padding(vertical = CELL_PADDING),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("${temperatures[i].trim()}$celsius", style = type.cardTitle, color = scheme.onSurface, maxLines = 1, textAlign = TextAlign.Center)
                    Text(balancing.getOrElse(i) { DASH }, style = type.label, color = scheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun GridSection(state: ChargingTechState) {
    Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
        Header(R.string.header_GridParameters)
        Tiles(
            listOf(
                stringResource(R.string.label_MainsCurrentType) to state.mainsCurrentType,
                stringResource(R.string.label_MainsActivePowerConsumed) to state.mainsActivePower,
            ),
        )
        ValueTile(stringResource(R.string.label_phaseCurrent), phases(state.phaseCurrents), Modifier.fillMaxWidth())
        ValueTile(stringResource(R.string.label_PhaseVoltage), phases(state.phaseVoltages), Modifier.fillMaxWidth())
        ValueTile(stringResource(R.string.label_InterPhaseVoltage), phases(state.interPhaseVoltages), Modifier.fillMaxWidth())
        Tiles(
            listOf(
                stringResource(R.string.label_GroundResistanceOhm) to state.groundResistance,
                stringResource(R.string.label_SupervisorState) to state.supervisorState,
                stringResource(R.string.label_CompletionStatus) to state.completionStatus,
            ),
        )
    }
}

@Composable
private fun EvseSection(e: EvseTexts) {
    Section(
        R.string.header_EVSEParameters,
        listOf(
            R.string.EVSEStatus to e.status,
            R.string.EVSEFailureStatus to e.failureStatus,
            R.string.EVReady to e.evReady,
            R.string.CPLCComStatus to e.cplcComStatus,
            R.string.EVRequestState to e.evRequestState,
            R.string.EVSEState to e.state,
            R.string.EVSEMaxPower to e.maxPower,
            R.string.EVSEPowerLimitReached to e.powerLimitReached,
            R.string.EVSEMaxVoltage to e.maxVoltage,
            R.string.EVSEPresentVoltage to e.presentVoltage,
            R.string.EVSEVoltageLimitReached to e.voltageLimitReached,
            R.string.EVSEMaxCurrent to e.maxCurrent,
            R.string.EVSEPresentCurrent to e.presentCurrent,
            R.string.EVSECurrentLimitReached to e.currentLimitReached,
        ),
    )
}

/** The three phases in one line, "-" while none came. */
private fun phases(values: List<String>): String = if (values.all { it == DASH }) DASH else values.joinToString(" / ") { it.trim() }

private const val COMPARTMENTS_PER_ROW = 6
private val GAP = 8.dp
private val CELL_GAP = 4.dp
private val CELL_PADDING = 8.dp
private val HEADER_TOP = 8.dp
private val SCREEN_VERTICAL = 12.dp

@PreviewAll
@Composable
private fun ModernChargingTechScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernChargingTechScreen(
            ChargingTechState(
                car = Car.ZOE_PH2,
                plug = "Connected",
                maxPilot = "16",
                userSoc = "80.0",
                compartmentTemperatures = List(12) { " 15" },
                balancing = List(12) { "00" },
            ),
            debugText = "#Debug",
        )
    }
}
