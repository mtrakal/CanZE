package lu.fisch.canze.ui.charging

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
import androidx.compose.ui.res.stringArrayResource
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

/** The technical charging screen (was `ChargingTechActivity`). */
@Composable
fun ChargingTechRoute(onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    val container = CanZeApplication.container
    val car = container.currentCar()
    val lists = chargingTechLists(car)
    val viewModel = viewModel { ChargingTechViewModel(container.observeChargingTech, car, lists) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.ChargingTech.title, onBack, onBluetoothClick) {
        ChargingTechScreen(state, rememberDebugText())
    }
}

@Composable
private fun chargingTechLists(car: Car) = ChargingTechLists(
    plugStatus = stringArrayResource(R.array.list_PlugStatus).toList(),
    mainsCurrentType = stringArrayResource(R.array.list_MainsCurrentType).toList(),
    supervisorState = stringArrayResource(if (car == Car.ZOE_PH2) R.array.list_SupervisorStatePh2 else R.array.list_SupervisorState).toList(),
    completionStatus = stringArrayResource(R.array.list_CompletionStatus).toList(),
    evseStatus = stringArrayResource(R.array.list_EVSEStatus).toList(),
    evseFailureStatus = stringArrayResource(R.array.list_EVSEFailureStatus).toList(),
    evReady = stringArrayResource(R.array.list_EVReady).toList(),
    cplcComStatus = stringArrayResource(R.array.list_CPLCComStatus).toList(),
    evRequestState = stringArrayResource(R.array.list_EVRequestState).toList(),
    evseState = stringArrayResource(R.array.list_EVSEState).toList(),
    limitReached = stringArrayResource(R.array.list_EVSELimitReached).toList(),
)

/**
 * `activity_chargingtech.xml` 1:1: a scrolling list of label/value tables (charger, battery,
 * driving, compartment temperatures and balancing, grid, CCS station) and the debug line.
 */
@Composable
fun ChargingTechScreen(state: ChargingTechState, debugText: String) {
    val spacing = CanzeTheme.spacing
    val header = CanzeTheme.text.bodyBold
    val sectionTop = Modifier.padding(top = spacing.medium)
    Column(Modifier.fillMaxSize().padding(spacing.screen)) {
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            ViewText(stringResource(R.string.header_Charging), Modifier.fillMaxWidth(), style = header)
            ViewTable(
                listOf(
                    labelRow(stringResource(R.string.label_Plug), state.plug),
                    labelRow(stringResource(R.string.label_max_pilot), state.maxPilot),
                    labelRow(stringResource(R.string.label_AvChPwr), state.availableChargingPower),
                ),
            )
            ViewText(stringResource(R.string.header_Battery), sectionTop, style = header)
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
            ViewText(stringResource(R.string.header_DrivingCh), sectionTop, style = header)
            ViewTable(listOf(labelRow(stringResource(R.string.label_DISTA), state.range)))
            ViewText(stringResource(R.string.header_CompTemp), sectionTop, style = header)
            ViewTable(
                listOf(
                    TableRowSpec((state.compartmentTemperatures + stringResource(R.string.unit_Celsius)).map { compartmentCell(it) }),
                    TableRowSpec((state.balancing + "").map { compartmentCell(it) }),
                ),
            )
            ViewText(stringResource(R.string.header_GridParameters), sectionTop, style = header)
            ViewTable(
                listOf(
                    labelRow(stringResource(R.string.label_MainsCurrentType), state.mainsCurrentType),
                    labelRow(stringResource(R.string.label_phaseCurrent), state.phaseCurrents[0]),
                    labelRow("", state.phaseCurrents[1]),
                    labelRow("", state.phaseCurrents[2]),
                    labelRow(stringResource(R.string.label_PhaseVoltage), state.phaseVoltages[0]),
                    labelRow("", state.phaseVoltages[1]),
                    labelRow("", state.phaseVoltages[2]),
                    labelRow(stringResource(R.string.label_InterPhaseVoltage), state.interPhaseVoltages[0]),
                    labelRow("", state.interPhaseVoltages[1]),
                    labelRow("", state.interPhaseVoltages[2]),
                    labelRow(stringResource(R.string.label_MainsActivePowerConsumed), state.mainsActivePower),
                    labelRow(stringResource(R.string.label_GroundResistanceOhm), state.groundResistance),
                    labelRow(stringResource(R.string.label_SupervisorState), state.supervisorState),
                    labelRow(stringResource(R.string.label_CompletionStatus), state.completionStatus),
                ),
            )
            ViewText(stringResource(R.string.header_EVSEParameters), sectionTop, style = header)
            if (state.showEvse) {
                val e = state.evse
                ViewTable(
                    listOf(
                        evseRow(stringResource(R.string.EVSEStatus), e.status),
                        evseRow(stringResource(R.string.EVSEFailureStatus), e.failureStatus),
                        evseRow(stringResource(R.string.EVReady), e.evReady),
                        evseRow(stringResource(R.string.CPLCComStatus), e.cplcComStatus),
                        evseRow(stringResource(R.string.EVRequestState), e.evRequestState),
                        evseRow(stringResource(R.string.EVSEState), e.state),
                        evseRow(stringResource(R.string.EVSEMaxPower), e.maxPower),
                        evseRow(stringResource(R.string.EVSEPowerLimitReached), e.powerLimitReached),
                        evseRow(stringResource(R.string.EVSEMaxVoltage), e.maxVoltage),
                        evseRow(stringResource(R.string.EVSEPresentVoltage), e.presentVoltage),
                        evseRow(stringResource(R.string.EVSEVoltageLimitReached), e.voltageLimitReached),
                        evseRow(stringResource(R.string.EVSEMaxCurrent), e.maxCurrent),
                        evseRow(stringResource(R.string.EVSEPresentCurrent), e.presentCurrent),
                        evseRow(stringResource(R.string.EVSECurrentLimitReached), e.currentLimitReached),
                    ),
                )
            }
        }
        DebugLine(debugText)
    }
}

/** Label 70 %, value 30 % right aligned (`layout_weight` 0.7 / 0.3, `width="0dp"`). */
internal fun labelRow(label: String, value: String) = TableRowSpec(
    listOf(
        TableCell(label, weight = 0.7f, zeroWidth = true),
        TableCell(value, weight = 0.3f, zeroWidth = true, gravity = Alignment.TopEnd),
    ),
)

/** The CCS table gives the value the same weight as the label (0.7 / 0.7). */
private fun evseRow(label: String, value: String) = TableRowSpec(
    listOf(
        TableCell(label, weight = 0.7f, zeroWidth = true),
        TableCell(value, weight = 0.7f, zeroWidth = true, gravity = Alignment.TopEnd),
    ),
)

/** 13 equal columns: 12 compartments and the unit. */
private fun compartmentCell(text: String) = TableCell(text, weight = 0.3f, zeroWidth = true)
