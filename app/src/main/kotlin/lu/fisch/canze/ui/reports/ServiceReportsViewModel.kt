package lu.fisch.canze.ui.reports

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.reports.AuxReport
import lu.fisch.canze.domain.reports.BatteryReport
import lu.fisch.canze.domain.reports.ChargingCheckReport
import lu.fisch.canze.domain.reports.ChargingCheckUseCase
import lu.fisch.canze.domain.reports.OdometerReport
import lu.fisch.canze.domain.reports.ServiceReportsUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** The read-only service reports. */
enum class ReportKind { BATTERY, AUX, ODOMETER, CHARGING }

@Immutable
data class ServiceReportsState(
    /** The reports know the ECUs of a ZOE phase 1 only. */
    val supported: Boolean,
    /** The report being read, null when none is. */
    val running: ReportKind? = null,
    val battery: BatteryReport? = null,
    val aux: AuxReport? = null,
    val odometer: OdometerReport? = null,
    val charging: ChargingCheckReport? = null,
)

sealed interface ServiceReportsIntent {
    data class Run(val kind: ReportKind) : ServiceReportsIntent
}

sealed interface ServiceReportsEffect

class ServiceReportsViewModel(
    private val reports: ServiceReportsUseCase,
    private val charging: ChargingCheckUseCase,
    car: Car,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : MviViewModel<ServiceReportsState, ServiceReportsIntent, ServiceReportsEffect>() {

    private val mutableState = MutableStateFlow(ServiceReportsState(supported = car.isZoePh1))
    override val state: StateFlow<ServiceReportsState> = mutableState.asStateFlow()

    override fun onIntent(intent: ServiceReportsIntent) {
        when (intent) {
            is ServiceReportsIntent.Run -> run(intent.kind)
        }
    }

    /** One report at a time: they share the dongle. */
    private fun run(kind: ReportKind) {
        val current = mutableState.value
        if (!current.supported || current.running != null) return
        mutableState.update { it.copy(running = kind) }
        viewModelScope.launch(io) {
            try {
                when (kind) {
                    ReportKind.BATTERY -> reports.battery().let { report -> mutableState.update { it.copy(battery = report) } }
                    ReportKind.AUX -> reports.aux().let { report -> mutableState.update { it.copy(aux = report) } }
                    ReportKind.ODOMETER -> reports.odometer().let { report -> mutableState.update { it.copy(odometer = report) } }
                    ReportKind.CHARGING -> charging.check().let { report -> mutableState.update { it.copy(charging = report) } }
                }
            } finally {
                mutableState.update { it.copy(running = null) }
            }
        }
    }
}
