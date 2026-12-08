package lu.fisch.canze.ui.fieldtest

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.fieldtest.FieldTestValue
import lu.fisch.canze.domain.fieldtest.ObserveFieldTestUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FieldCatalog
import lu.fisch.canze.domain.obd.FieldInfo
import lu.fisch.canze.domain.obd.ObdRepository

@OptIn(ExperimentalCoroutinesApi::class)
class FieldTestViewModelTest :
    ShouldSpec({
        val locale = Locale.getDefault()
        beforeTest {
            Dispatchers.setMain(UnconfinedTestDispatcher())
            Locale.setDefault(Locale.US)
        }
        afterTest {
            Dispatchers.resetMain()
            Locale.setDefault(locale)
        }

        val catalog: FieldCatalog = mockk {
            every { info(any()) } answers { FieldInfo(firstArg<String>().take(3), "Nm", 1) }
        }

        context("the use case") {
            should("poll the four fields as often as they come") {
                val obd = FakeObdRepository().apply { emit(mapOf(ObserveFieldTestUseCase.PEDAL to 35.0)) }

                val values = ObserveFieldTestUseCase(obd, catalog)().first()

                values.map { it.value } shouldBe listOf(null, null, 35.0, null)
                values[2].info shouldBe FieldInfo("7ec", "Nm", 1)
                obd.observed shouldBe listOf(listOf("77e.623025.24", "7ec.622247.24", "7ec.62202e.24", "7bc.624b7d.28"))
                obd.intervals shouldBe listOf(ObdRepository.INTERVAL_FRAME_RATE)
            }
        }

        context("the state") {
            should("leave the texts empty before the first value") {
                FieldTestViewModel(ObserveFieldTestUseCase(FakeObdRepository(), catalog), 9.32).state.value shouldBe FieldTestState()
            }

            should("show name, value and unit with a line break, the motor torques scaled to the wheels") {
                val info = FieldInfo("PEBTorque", "N·m", 1)

                FieldTestViewModel.lineOf(FieldTestValue(ObserveFieldTestUseCase.PEB_TORQUE, info, 12.34), 9.32) shouldBe
                    FieldTestLine("PEBTorque:12.3N·m\n", 115)
                FieldTestViewModel.lineOf(FieldTestValue(ObserveFieldTestUseCase.PEDAL, info.copy(decimals = 0), 35.6), 9.32) shouldBe
                    FieldTestLine("PEBTorque:36N·m\n", 35)
                FieldTestViewModel.lineOf(FieldTestValue(ObserveFieldTestUseCase.PEDAL, info, Double.NaN), 9.32) shouldBe
                    FieldTestLine("PEBTorque:NaNN·m\n", 0)
            }

            should("follow the values") {
                runTest {
                    val obd = FakeObdRepository().apply { emit(mapOf(ObserveFieldTestUseCase.MIN_EFFECTIVE_TORQUE to -10.0)) }

                    val state = FieldTestViewModel(ObserveFieldTestUseCase(obd, catalog), 10.0).state.first { it != FieldTestState() }

                    state.lines[1] shouldBe FieldTestLine("7ec:-10.0Nm\n", -100)
                }
            }
        }
    })
