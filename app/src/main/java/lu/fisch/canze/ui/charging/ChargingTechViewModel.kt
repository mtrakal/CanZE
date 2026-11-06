package lu.fisch.canze.ui.charging

import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.charging.ChargingTechValues
import lu.fisch.canze.domain.charging.ObserveChargingTechUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** The string lists (`R.array.list_*`) the technical charging screen shows states with. */
data class ChargingTechLists(
    val plugStatus: List<String> = emptyList(),
    val mainsCurrentType: List<String> = emptyList(),
    /** `list_SupervisorStatePh2` on a ZOE phase 2, else `list_SupervisorState`. */
    val supervisorState: List<String> = emptyList(),
    val completionStatus: List<String> = emptyList(),
    val evseStatus: List<String> = emptyList(),
    val evseFailureStatus: List<String> = emptyList(),
    val evReady: List<String> = emptyList(),
    val cplcComStatus: List<String> = emptyList(),
    val evRequestState: List<String> = emptyList(),
    val evseState: List<String> = emptyList(),
    val limitReached: List<String> = emptyList(),
)

/** The texts of the CCS station table (shown on a ZOE phase 2 only). */
data class EvseTexts(
    val status: String = DASH,
    val failureStatus: String = DASH,
    val evReady: String = DASH,
    val cplcComStatus: String = DASH,
    val evRequestState: String = DASH,
    val state: String = DASH,
    val maxPower: String = DASH,
    val powerLimitReached: String = DASH,
    val maxVoltage: String = DASH,
    val presentVoltage: String = DASH,
    val voltageLimitReached: String = DASH,
    val maxCurrent: String = DASH,
    val presentCurrent: String = DASH,
    val currentLimitReached: String = DASH,
)

/** Everything the technical charging screen draws; "-" until a value came. */
data class ChargingTechState(
    val car: Car,
    val plug: String = DASH,
    val maxPilot: String = DASH,
    val availableChargingPower: String = DASH,
    val userSoc: String = DASH,
    val realSoc: String = DASH,
    val maxCharge: String = DASH,
    val availableEnergy: String = DASH,
    val energyToFull: String = DASH,
    val dcPower: String = DASH,
    val current: String = DASH,
    val voltage: String = DASH,
    val stateOfHealth: String = DASH,
    val hvKilometers: String = DASH,
    val range: String = DASH,
    val compartmentTemperatures: List<String> = List(ChargingTechValues.COMPARTMENTS) { DASH },
    val balancing: List<String> = List(ChargingTechValues.COMPARTMENTS) { DASH },
    val mainsCurrentType: String = DASH,
    val phaseCurrents: List<String> = List(3) { DASH },
    val phaseVoltages: List<String> = List(3) { DASH },
    val interPhaseVoltages: List<String> = List(3) { DASH },
    val mainsActivePower: String = DASH,
    val groundResistance: String = DASH,
    val supervisorState: String = DASH,
    val completionStatus: String = DASH,
    val evse: EvseTexts = EvseTexts(),
) {
    /** The CCS table is visible on a ZOE phase 2 only. */
    val showEvse: Boolean get() = car == Car.ZOE_PH2
}

/** `@string/default_Dash`, the text before the first value. */
const val DASH = "-"

/** The technical charging screen has no user actions. */
class ChargingTechViewModel(observe: ObserveChargingTechUseCase, car: Car, lists: ChargingTechLists) :
    MviViewModel<ChargingTechState, Nothing, Nothing>() {

    override val state: StateFlow<ChargingTechState> = observe()
        .scan(ChargingTechState(car)) { previous, values -> next(previous, values, lists) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ChargingTechState(car))

    override fun onIntent(intent: Nothing) = Unit

    companion object {
        /**
         * The texts after new [values], as `ChargingTechActivity.onFieldUpdateEvent` set them: a value
         * not polled (null) or a state number outside its list keeps the previous text.
         */
        fun next(previous: ChargingTechState, values: ChargingTechValues, lists: ChargingTechLists): ChargingTechState {
            val p = previous
            val v = values
            // energy to full is only computed with a usable state of charge
            val usoc = (v.userSoc ?: Double.NaN) / 100.0
            val energyToFull = if (v.availableEnergy != null && usoc > 0) {
                format("%.1f", v.availableEnergy * (1 - usoc) / usoc)
            } else {
                p.energyToFull
            }
            return p.copy(
                plug = pick(p.plug, v.plugConnected, lists.plugStatus),
                maxPilot = whole(p.maxPilot, v.acPilot),
                availableChargingPower = v.availableChargingPower?.let { if (it > 45.0) DASH else decimal(it) } ?: p.availableChargingPower,
                userSoc = decimal(p.userSoc, v.userSoc),
                realSoc = decimal(p.realSoc, v.realSoc),
                maxCharge = decimal(p.maxCharge, v.maxCharge),
                availableEnergy = decimal(p.availableEnergy, v.availableEnergy),
                energyToFull = energyToFull,
                // the DC power from the voltage last read (0 before the first)
                dcPower = v.batteryCurrent?.let { format("%.1f", (v.batteryVoltage ?: 0.0) * it / 1000.0) } ?: p.dcPower,
                current = decimal(p.current, v.batteryCurrent),
                voltage = decimal(p.voltage, v.batteryVoltage),
                stateOfHealth = whole(p.stateOfHealth, v.stateOfHealth),
                hvKilometers = whole(p.hvKilometers, v.hvKilometers),
                range = v.rangeEstimate?.let { if (it >= 1023) "---" else format("%.0f", it) } ?: p.range,
                compartmentTemperatures = p.compartmentTemperatures.mapIndexed { i, text ->
                    v.compartmentTemperatures[i]?.let { format(FORMAT_TEMPERATURE, it) } ?: text
                },
                balancing = p.balancing.mapIndexed { i, text ->
                    v.balancingBytes[i]?.let { format(FORMAT_BALANCING, it.toInt()) } ?: text
                },
                mainsCurrentType = pick(p.mainsCurrentType, v.mainsCurrentType, lists.mainsCurrentType),
                phaseCurrents = p.phaseCurrents.mapIndexed { i, text -> decimal(text, v.phaseCurrents[i]) },
                phaseVoltages = p.phaseVoltages.mapIndexed { i, text -> decimal(text, v.phaseVoltages[i]) },
                interPhaseVoltages = p.interPhaseVoltages.mapIndexed { i, text -> decimal(text, v.interPhaseVoltages[i]) },
                mainsActivePower = decimal(p.mainsActivePower, v.mainsActivePower),
                groundResistance = decimal(p.groundResistance, v.groundResistance),
                supervisorState = pick(p.supervisorState, v.supervisorState, lists.supervisorState),
                completionStatus = pick(p.completionStatus, v.completionStatus, lists.completionStatus),
                evse = p.evse.let { e ->
                    val ev = v.evse
                    EvseTexts(
                        status = pick(e.status, ev.status, lists.evseStatus),
                        failureStatus = pick(e.failureStatus, ev.failureStatus, lists.evseFailureStatus),
                        evReady = pick(e.evReady, ev.evReady, lists.evReady),
                        cplcComStatus = pick(e.cplcComStatus, ev.cplcComStatus, lists.cplcComStatus),
                        evRequestState = pick(e.evRequestState, ev.evRequestState, lists.evRequestState),
                        state = pick(e.state, ev.state, lists.evseState),
                        maxPower = decimal(e.maxPower, ev.maxPower),
                        powerLimitReached = pick(e.powerLimitReached, ev.powerLimitReached, lists.limitReached),
                        maxVoltage = decimal(e.maxVoltage, ev.maxVoltage),
                        presentVoltage = decimal(e.presentVoltage, ev.presentVoltage),
                        voltageLimitReached = pick(e.voltageLimitReached, ev.voltageLimitReached, lists.limitReached),
                        maxCurrent = decimal(e.maxCurrent, ev.maxCurrent),
                        presentCurrent = decimal(e.presentCurrent, ev.presentCurrent),
                        currentLimitReached = pick(e.currentLimitReached, ev.currentLimitReached, lists.limitReached),
                    )
                },
            )
        }

        /** `DefaultFormatTemperature` / `DefaultFormatBalancing` of the activity. */
        const val FORMAT_TEMPERATURE = "%3.0f"
        const val FORMAT_BALANCING = "%02X"

        private fun format(format: String, vararg args: Any): String = String.format(Locale.getDefault(), format, *args)

        /** The default of the activity: no value shows empty, else one decimal. */
        private fun decimal(value: Double): String = if (value.isNaN()) "" else format("%.1f", value)

        private fun decimal(previous: String, value: Double?): String = value?.let { decimal(it) } ?: previous

        private fun whole(previous: String, value: Double?): String = value?.let { format("%.0f", it) } ?: previous

        /** The list entry of the state number (NaN counts as 0, as `toInt()` makes it). */
        private fun pick(previous: String, value: Double?, list: List<String>): String {
            val index = value?.toInt() ?: return previous
            return list.getOrNull(index) ?: previous
        }
    }
}
