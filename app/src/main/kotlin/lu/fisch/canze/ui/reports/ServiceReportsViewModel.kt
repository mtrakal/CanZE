package lu.fisch.canze.ui.reports

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.coroutines.DispatcherProvider
import lu.fisch.canze.domain.reports.AuxReport
import lu.fisch.canze.domain.reports.BatteryReport
import lu.fisch.canze.domain.reports.ChargingCheckReport
import lu.fisch.canze.domain.reports.ChargingCheckUseCase
import lu.fisch.canze.domain.reports.ClusterTest
import lu.fisch.canze.domain.reports.ClusterTestUseCase
import lu.fisch.canze.domain.reports.OdometerReport
import lu.fisch.canze.domain.reports.ServiceReportsUseCase
import lu.fisch.canze.domain.reports.TcuInspectionUseCase
import lu.fisch.canze.domain.reports.TcuReport
import lu.fisch.canze.ui.mvi.MviViewModel

/** The read-only service reports. */
enum class ReportKind { BATTERY, AUX, ODOMETER, CHARGING, TCU, CLUSTER_TEST }

/** The restart of the TCU: asked for (waiting for the confirmation), done, or refused. */
@Immutable
sealed interface TcuRestart {
    data object Asking : TcuRestart

    data object Done : TcuRestart

    data class Failed(val reason: String) : TcuRestart
}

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
    val tcu: TcuReport? = null,
    val tcuRestart: TcuRestart? = null,
    /** The cluster self-test running now. */
    val clusterTest: ClusterTest? = null,
    val clusterTestFailure: String? = null,
)

sealed interface ServiceReportsIntent {
    data class Run(val kind: ReportKind) : ServiceReportsIntent

    /** Asks to restart the TCU (confirmed with [ConfirmRestart]). */
    data object RestartTcu : ServiceReportsIntent

    data object ConfirmRestart : ServiceReportsIntent

    data object CancelRestart : ServiceReportsIntent

    /** Starts a cluster self-test (stopping the one running). */
    data class StartTest(val test: ClusterTest) : ServiceReportsIntent

    data object StopTest : ServiceReportsIntent
}

sealed interface ServiceReportsEffect

class ServiceReportsViewModel(
    private val reports: ServiceReportsUseCase,
    private val charging: ChargingCheckUseCase,
    private val tcu: TcuInspectionUseCase,
    private val clusterTests: ClusterTestUseCase,
    car: Car,
    private val dispatchers: DispatcherProvider,
) : MviViewModel<ServiceReportsState, ServiceReportsIntent, ServiceReportsEffect>() {

    private val mutableState = MutableStateFlow(ServiceReportsState(supported = car.isZoePh1))
    override val state: StateFlow<ServiceReportsState> = mutableState.asStateFlow()

    override fun onIntent(intent: ServiceReportsIntent) {
        when (intent) {
            is ServiceReportsIntent.Run -> run(intent.kind)
            ServiceReportsIntent.RestartTcu -> if (state.value.supported) mutableState.update { it.copy(tcuRestart = TcuRestart.Asking) }
            ServiceReportsIntent.CancelRestart -> mutableState.update { it.copy(tcuRestart = null) }
            ServiceReportsIntent.ConfirmRestart -> restart()
            is ServiceReportsIntent.StartTest -> test(intent.test)
            ServiceReportsIntent.StopTest -> test(null)
        }
    }

    /** Stops the running self-test, then starts [next] (none: just stop). */
    private fun test(next: ClusterTest?) {
        val current = mutableState.value
        if (!current.supported || current.running != null) return
        mutableState.update { it.copy(running = ReportKind.CLUSTER_TEST, clusterTestFailure = null) }
        viewModelScope.launch(dispatchers.io) {
            try {
                current.clusterTest?.let { clusterTests.stop(it) }
                val failure = next?.let { clusterTests.start(it) }
                mutableState.update { it.copy(clusterTest = next.takeIf { failure == null }, clusterTestFailure = failure) }
            } finally {
                mutableState.update { it.copy(running = null) }
            }
        }
    }

    private fun restart() {
        val current = mutableState.value
        if (current.tcuRestart != TcuRestart.Asking || current.running != null) return
        mutableState.update { it.copy(tcuRestart = null, running = ReportKind.TCU) }
        viewModelScope.launch(dispatchers.io) {
            try {
                val failure = tcu.reboot()
                mutableState.update { it.copy(tcuRestart = failure?.let(TcuRestart::Failed) ?: TcuRestart.Done) }
            } finally {
                mutableState.update { it.copy(running = null) }
            }
        }
    }

    /** One report at a time: they share the dongle. */
    private fun run(kind: ReportKind) {
        val current = mutableState.value
        if (!current.supported || current.running != null) return
        mutableState.update { it.copy(running = kind) }
        viewModelScope.launch(dispatchers.io) {
            try {
                when (kind) {
                    ReportKind.BATTERY -> reports.battery().let { report -> mutableState.update { it.copy(battery = report) } }
                    ReportKind.AUX -> reports.aux().let { report -> mutableState.update { it.copy(aux = report) } }
                    ReportKind.ODOMETER -> reports.odometer().let { report -> mutableState.update { it.copy(odometer = report) } }
                    ReportKind.CHARGING -> charging.check().let { report -> mutableState.update { it.copy(charging = report) } }
                    ReportKind.TCU -> tcu.inspect().let { report -> mutableState.update { it.copy(tcu = report) } }
                    ReportKind.CLUSTER_TEST -> Unit
                }
            } finally {
                mutableState.update { it.copy(running = null) }
            }
        }
    }
}
