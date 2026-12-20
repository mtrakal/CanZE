package lu.fisch.canze.androidauto

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.domain.battery.ObserveBatteryUseCase
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.charging.ObserveChargingUseCase
import lu.fisch.canze.domain.driving.ObserveDrivingUseCase
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.settings.SettingsRepository
import lu.fisch.canze.ui.battery.BatteryViewModel
import lu.fisch.canze.ui.charging.ChargingViewModel
import lu.fisch.canze.ui.driving.DrivingViewModel

/** The dashboards of Android Auto, in the order of their actions. */
enum class AaPanel { DRIVING, BATTERY, CHARGING }

/** [obd] as it is, but every field is polled as in the background (Android Auto works with the phone locked). */
class BackgroundObdRepository(private val obd: ObdRepository) : ObdRepository by obd {
    override fun observe(fieldSids: List<String>, intervalMs: Int): Flow<Map<String, Double>> = obd.observeInBackground(fieldSids, intervalMs)
}

/**
 * The values of the Android Auto dashboards (plan 3, AA.2): the view models of the phone screens
 * (the same values and eco smoothing), fed from [obd] polled in the background. Only the collected
 * [pane] polls its fields. [clear] ends the view models (the car screen is gone).
 */
class AaDashboardSource(obd: ObdRepository, settings: SettingsRepository, car: () -> Car, milesMode: Boolean) {
    private val store = ViewModelStore()
    private val background = BackgroundObdRepository(obd)

    private val driving by lazy { viewModel { DrivingViewModel(ObserveDrivingUseCase(background), settings, milesMode) } }
    private val battery by lazy {
        viewModel { BatteryViewModel(ObserveBatteryUseCase(background, car), car(), dispatchers = CanZeApplication.container.dispatchers) }
    }
    private val charging by lazy {
        viewModel { ChargingViewModel(ObserveChargingUseCase(background, car), dispatchers = CanZeApplication.container.dispatchers) }
    }

    /** The rows of [panel], new on every change of its values. */
    fun pane(panel: AaPanel): Flow<AaPane> = when (panel) {
        AaPanel.DRIVING -> combine(driving.state, driving.eco, AaDashboard::driving)
        AaPanel.BATTERY -> battery.state.map(AaDashboard::battery)
        AaPanel.CHARGING -> charging.state.map(AaDashboard::charging)
    }

    fun clear() = store.clear()

    private inline fun <reified T : ViewModel> viewModel(crossinline create: () -> T): T =
        ViewModelProvider.create(store, viewModelFactory { initializer { create() } })[T::class]
}
