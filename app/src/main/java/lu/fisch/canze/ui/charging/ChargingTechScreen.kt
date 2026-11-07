package lu.fisch.canze.ui.charging

import androidx.annotation.StringRes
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.TableCell
import lu.fisch.canze.ui.components.TableRowSpec
import lu.fisch.canze.ui.components.ViewTable
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The technical charging screen (was `ChargingTechActivity`). */
@Composable
fun ChargingTechRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChargingTechViewModel = LocalContext.current.resources.let { resources ->
        viewModel {
            val container = CanZeApplication.container
            val car = container.currentCar()
            ChargingTechViewModel(container.observeChargingTech, car, ChargingTechLists.from(resources, car))
        }
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.ChargingTech.title, onBack, onBluetoothClick, modifier) {
        ChargingTechScreen(state, rememberDebugText())
    }
}

/**
 * `activity_chargingtech.xml` 1:1: a scrolling list of label/value tables (charger, battery,
 * driving, compartment temperatures and balancing, grid, CCS station) and the debug line.
 */
@Composable
fun ChargingTechScreen(state: ChargingTechState, debugText: String, modifier: Modifier = Modifier) {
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
            ChargerSection(state)
            BatterySection(state)
            SectionHeader(R.string.header_DrivingCh)
            ViewTable(listOf(labelRow(stringResource(R.string.label_DISTA), state.range)))
            CompartmentSection(state)
            GridSection(state)
            SectionHeader(R.string.header_EVSEParameters)
            if (state.showEvse) EvseTable(state.evse)
        }
        DebugLine(debugText)
    }
}

/** A bold header with 10dp above it; the first one has none. */
@Composable
internal fun SectionHeader(@StringRes title: Int, modifier: Modifier = Modifier, first: Boolean = false) {
    ViewText(
        stringResource(title),
        if (first) modifier else modifier.padding(top = CanzeTheme.spacing.medium),
        style = CanzeTheme.text.bodyBold,
    )
}

@Composable
private fun ChargerSection(state: ChargingTechState) {
    SectionHeader(R.string.header_Charging, Modifier.fillMaxWidth(), first = true)
    ViewTable(
        listOf(
            labelRow(stringResource(R.string.label_Plug), state.plug),
            labelRow(stringResource(R.string.label_max_pilot), state.maxPilot),
            labelRow(stringResource(R.string.label_AvChPwr), state.availableChargingPower),
        ),
    )
}

@Composable
private fun BatterySection(state: ChargingTechState) {
    SectionHeader(R.string.header_Battery)
    ViewTable(
        listOf(
            labelRow(stringResource(R.string.label_UserSOC), state.userSoc),
            labelRow(stringResource(R.string.label_RealSOC), state.realSoc),
            labelRow(stringResource(R.string.label_max_charge), state.maxCharge),
            labelRow(stringResource(R.string.label_AvEner), state.availableEnergy),
            labelRow(stringResource(R.string.label_ETF), state.energyToFull),
            labelRow(stringResource(R.string.label_DcPwr), state.dcPower),
            labelRow(stringResource(R.string.label_Amps), state.current),
            labelRow(stringResource(R.string.label_Volt), state.voltage),
            labelRow(stringResource(R.string.label_SOH), state.stateOfHealth),
            labelRow(stringResource(R.string.label_HKM), state.hvKilometers),
        ),
    )
}

/** 13 equal columns: 12 compartment temperatures and the unit, the balancing bytes below. */
@Composable
private fun CompartmentSection(state: ChargingTechState) {
    SectionHeader(R.string.header_CompTemp)
    ViewTable(
        listOf(
            TableRowSpec((state.compartmentTemperatures + stringResource(R.string.unit_Celsius)).map { compartmentCell(it) }),
            TableRowSpec((state.balancing + "").map { compartmentCell(it) }),
        ),
    )
}

@Composable
private fun GridSection(state: ChargingTechState) {
    SectionHeader(R.string.header_GridParameters)
    ViewTable(
        listOf(labelRow(stringResource(R.string.label_MainsCurrentType), state.mainsCurrentType)) +
            phaseRows(stringResource(R.string.label_phaseCurrent), state.phaseCurrents) +
            phaseRows(stringResource(R.string.label_PhaseVoltage), state.phaseVoltages) +
            phaseRows(stringResource(R.string.label_InterPhaseVoltage), state.interPhaseVoltages) +
            listOf(
                labelRow(stringResource(R.string.label_MainsActivePowerConsumed), state.mainsActivePower),
                labelRow(stringResource(R.string.label_GroundResistanceOhm), state.groundResistance),
                labelRow(stringResource(R.string.label_SupervisorState), state.supervisorState),
                labelRow(stringResource(R.string.label_CompletionStatus), state.completionStatus),
            ),
    )
}

/** The CCS table gives the value the same weight as the label (0.7 / 0.7). */
@Composable
private fun EvseTable(e: EvseTexts) {
    val rows = listOf(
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
    )
    ViewTable(rows.map { (label, value) -> labelRow(stringResource(label), value, valueWeight = LABEL_WEIGHT) })
}

/** The label on the first of three rows, one value per row. */
private fun phaseRows(label: String, values: List<String>) = values.mapIndexed { i, value -> labelRow(if (i == 0) label else "", value) }

/** Label 70 %, value 30 % right aligned (`layout_weight` 0.7 / 0.3, `width="0dp"`). */
internal fun labelRow(label: String, value: String, valueWeight: Float = VALUE_WEIGHT) = TableRowSpec(
    listOf(
        TableCell(label, weight = LABEL_WEIGHT, zeroWidth = true),
        TableCell(value, weight = valueWeight, zeroWidth = true, gravity = Alignment.TopEnd),
    ),
)

/** One of 13 equal columns (`layout_weight="0.3"`, `width="0dp"`). */
private fun compartmentCell(text: String) = TableCell(text, weight = VALUE_WEIGHT, zeroWidth = true)

/** `layout_weight` of the label and value columns. */
internal const val LABEL_WEIGHT = 0.7f
internal const val VALUE_WEIGHT = 0.3f

@PreviewAll
@Composable
private fun ChargingTechScreenPreview() = CanzePreview {
    ChargingTechScreen(
        state = ChargingTechState(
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
