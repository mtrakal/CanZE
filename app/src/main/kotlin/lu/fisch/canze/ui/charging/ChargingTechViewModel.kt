package lu.fisch.canze.ui.charging

import android.content.res.Resources
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.charging.ChargingTechValues
import lu.fisch.canze.domain.charging.EvseValues
import lu.fisch.canze.domain.charging.ObserveChargingTechUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** The string lists (`R.array.list_*`) the technical charging screen shows states with. */
@Immutable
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
) {
    companion object {
        /** The lists of the current language, as `ChargingTechActivity` loaded them. */
        fun from(resources: Resources, car: Car): ChargingTechLists {
            fun list(id: Int) = resources.getStringArray(id).toList()
            return ChargingTechLists(
                plugStatus = list(R.array.list_PlugStatus),
                mainsCurrentType = list(R.array.list_MainsCurrentType),
                supervisorState = list(if (car == Car.ZOE_PH2) R.array.list_SupervisorStatePh2 else R.array.list_SupervisorState),
                completionStatus = list(R.array.list_CompletionStatus),
                evseStatus = list(R.array.list_EVSEStatus),
                evseFailureStatus = list(R.array.list_EVSEFailureStatus),
                evReady = list(R.array.list_EVReady),
                cplcComStatus = list(R.array.list_CPLCComStatus),
                evRequestState = list(R.array.list_EVRequestState),
                evseState = list(R.array.list_EVSEState),
                limitReached = list(R.array.list_EVSELimitReached),
            )
        }
    }
}

/** The texts of the CCS station table (shown on a ZOE phase 2 only). */
@Immutable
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
@Immutable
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
    val phaseCurrents: List<String> = List(ChargingTechValues.PHASES) { DASH },
    val phaseVoltages: List<String> = List(ChargingTechValues.PHASES) { DASH },
    val interPhaseVoltages: List<String> = List(ChargingTechValues.PHASES) { DASH },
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
class ChargingTechViewModel(observe: ObserveChargingTechUseCase, car: Car, lists: ChargingTechLists) : MviViewModel<ChargingTechState, Nothing, Nothing>() {

    override val state: StateFlow<ChargingTechState> = observe()
        .scan(ChargingTechState(car)) { previous, values -> next(previous, values, lists) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ChargingTechState(car))

    override fun onIntent(intent: Nothing) = Unit

    companion object {
        /** `DefaultFormatTemperature` / `DefaultFormatBalancing` of the activity. */
        const val FORMAT_TEMPERATURE = "%3.0f"
        const val FORMAT_BALANCING = "%02X"

        /** Above this the available charging power is not real (no charger). */
        private const val MAX_CHARGING_POWER_KW = 45.0

        /** A range estimate of 1023 km or more means "no estimate". */
        private const val NO_RANGE_KM = 1023
        private const val PERCENT = 100.0
        private const val WATT_PER_KILOWATT = 1000.0

        /**
         * The texts after new [values], as `ChargingTechActivity.onFieldUpdateEvent` set them: a value
         * not polled (null) or a state number outside its list keeps the previous text.
         */
        fun next(previous: ChargingTechState, values: ChargingTechValues, lists: ChargingTechLists): ChargingTechState =
            gridTexts(batteryTexts(chargerTexts(previous, values, lists), values), values, lists)
                .copy(evse = evseTexts(previous.evse, values.evse, lists))

        /** The charger section, range and odometer. */
        private fun chargerTexts(p: ChargingTechState, v: ChargingTechValues, lists: ChargingTechLists) = p.copy(
            plug = pick(p.plug, v.plugConnected, lists.plugStatus),
            maxPilot = whole(p.maxPilot, v.acPilot),
            availableChargingPower = v.availableChargingPower
                ?.let { if (it > MAX_CHARGING_POWER_KW) DASH else decimal(it) }
                ?: p.availableChargingPower,
            stateOfHealth = whole(p.stateOfHealth, v.stateOfHealth),
            hvKilometers = whole(p.hvKilometers, v.hvKilometers),
            range = v.rangeEstimate?.let { if (it >= NO_RANGE_KM) "---" else format("%.0f", it) } ?: p.range,
        )

        /** The battery section and the compartments. */
        private fun batteryTexts(p: ChargingTechState, v: ChargingTechValues): ChargingTechState {
            // energy to full is only computed with a usable state of charge
            val usoc = (v.userSoc ?: Double.NaN) / PERCENT
            val energyToFull = v.availableEnergy?.takeIf { usoc > 0 }?.let { format("%.1f", it * (1 - usoc) / usoc) }
            return p.copy(
                userSoc = decimal(p.userSoc, v.userSoc),
                realSoc = decimal(p.realSoc, v.realSoc),
                maxCharge = decimal(p.maxCharge, v.maxCharge),
                availableEnergy = decimal(p.availableEnergy, v.availableEnergy),
                energyToFull = energyToFull ?: p.energyToFull,
                // the DC power from the voltage last read (0 before the first)
                dcPower = v.batteryCurrent?.let { format("%.1f", (v.batteryVoltage ?: 0.0) * it / WATT_PER_KILOWATT) } ?: p.dcPower,
                current = decimal(p.current, v.batteryCurrent),
                voltage = decimal(p.voltage, v.batteryVoltage),
                compartmentTemperatures = p.compartmentTemperatures.mapIndexed { i, text ->
                    v.compartmentTemperatures[i]?.let { format(FORMAT_TEMPERATURE, it) } ?: text
                },
                balancing = p.balancing.mapIndexed { i, text ->
                    v.balancingBytes[i]?.let { format(FORMAT_BALANCING, it.toInt()) } ?: text
                },
            )
        }

        /** The grid section. */
        private fun gridTexts(p: ChargingTechState, v: ChargingTechValues, lists: ChargingTechLists) = p.copy(
            mainsCurrentType = pick(p.mainsCurrentType, v.mainsCurrentType, lists.mainsCurrentType),
            phaseCurrents = p.phaseCurrents.mapIndexed { i, text -> decimal(text, v.phaseCurrents[i]) },
            phaseVoltages = p.phaseVoltages.mapIndexed { i, text -> decimal(text, v.phaseVoltages[i]) },
            interPhaseVoltages = p.interPhaseVoltages.mapIndexed { i, text -> decimal(text, v.interPhaseVoltages[i]) },
            mainsActivePower = decimal(p.mainsActivePower, v.mainsActivePower),
            groundResistance = decimal(p.groundResistance, v.groundResistance),
            supervisorState = pick(p.supervisorState, v.supervisorState, lists.supervisorState),
            completionStatus = pick(p.completionStatus, v.completionStatus, lists.completionStatus),
        )

        /** The CCS station section. */
        private fun evseTexts(e: EvseTexts, v: EvseValues, lists: ChargingTechLists) = EvseTexts(
            status = pick(e.status, v.status, lists.evseStatus),
            failureStatus = pick(e.failureStatus, v.failureStatus, lists.evseFailureStatus),
            evReady = pick(e.evReady, v.evReady, lists.evReady),
            cplcComStatus = pick(e.cplcComStatus, v.cplcComStatus, lists.cplcComStatus),
            evRequestState = pick(e.evRequestState, v.evRequestState, lists.evRequestState),
            state = pick(e.state, v.state, lists.evseState),
            maxPower = decimal(e.maxPower, v.maxPower),
            powerLimitReached = pick(e.powerLimitReached, v.powerLimitReached, lists.limitReached),
            maxVoltage = decimal(e.maxVoltage, v.maxVoltage),
            presentVoltage = decimal(e.presentVoltage, v.presentVoltage),
            voltageLimitReached = pick(e.voltageLimitReached, v.voltageLimitReached, lists.limitReached),
            maxCurrent = decimal(e.maxCurrent, v.maxCurrent),
            presentCurrent = decimal(e.presentCurrent, v.presentCurrent),
            currentLimitReached = pick(e.currentLimitReached, v.currentLimitReached, lists.limitReached),
        )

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
