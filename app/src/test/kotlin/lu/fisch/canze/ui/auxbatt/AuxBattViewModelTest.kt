package lu.fisch.canze.ui.auxbatt

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.auxbatt.AuxBattValues
import lu.fisch.canze.domain.auxbatt.ObserveAuxBattUseCase
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.obd.FakeObdRepository

@OptIn(ExperimentalCoroutinesApi::class)
class AuxBattViewModelTest :
    ShouldSpec({
        var locale = Locale.getDefault()
        beforeTest {
            Dispatchers.setMain(UnconfinedTestDispatcher())
            locale = Locale.getDefault()
            Locale.setDefault(Locale.US)
        }
        afterTest {
            Dispatchers.resetMain()
            Locale.setDefault(locale)
        }

        val states = (0..9).map { "state $it" }
        val lists = AuxBattStatusLists(vehicleState = states, auxStatus = listOf("None", "Replace"))
        fun values(vehicleState: Double, auxStatus: Double) = AuxBattValues(12.64, Double.NaN, 40.0, vehicleState, 12.1, 2.0, auxStatus)

        should("collect voltage and vehicle state for the plot") {
            val values = AuxBattValues(12.6, 3.1, 40.0, 2.0, 12.4, 3.0, 1.0)
            val first = AuxBattViewModel.history(AuxBattState(), values, now = 1_000)
            val later = AuxBattViewModel.history(first, values.copy(voltage = Double.NaN), now = 3_000)

            first.voltageHistory shouldBe listOf(1_000L to 12.6)
            later.voltageHistory shouldBe listOf(1_000L to 12.6)
            later.stateHistory shouldBe listOf(1_000L to 2.0, 3_000L to 2.0)
            later.nowMs shouldBe 3_000
        }

        should("show one decimal and the status texts") {
            val state = AuxBattViewModel.reduce(AuxBattState(), values(3.0, 1.0), lists)

            state shouldBe AuxBattState("12.6", "NaN", "40.0", "state 3", "12.1", "2.0", "Replace", values(3.0, 1.0))
        }

        should("keep the last status text outside 0..7 or the list") {
            val before = AuxBattViewModel.reduce(AuxBattState(), values(3.0, 1.0), lists)

            val state = AuxBattViewModel.reduce(before, values(8.0, 5.0), lists)

            state.vehicleState shouldBe "state 3"
            state.auxStatus shouldBe "Replace"
        }

        should("show the first status without a value, as NaN.toInt() did") {
            runTest {
                val obd = FakeObdRepository().apply { emit(emptyMap()) }

                val state = AuxBattViewModel(ObserveAuxBattUseCase(obd), lists, dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher())).state.first {
                    it.values !=
                        null
                }

                state.vehicleState shouldBe "state 0"
                state.auxStatus shouldBe "None"
                state.voltage shouldBe "NaN"
            }
        }
    })
