package lu.fisch.canze.ui.climatech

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
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.clima.ClimaTechValues
import lu.fisch.canze.domain.clima.ObserveClimaTechUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FieldReading

@OptIn(ExperimentalCoroutinesApi::class)
class ClimaTechViewModelTest :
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

        val lists = ClimaStatusLists(cooling = listOf("Off", "Cooling"), conditioning = listOf("None", "Heating"), climate = listOf("Idle", "AC"))
        fun hvac(cooling: Double, conditioning: Double = 0.0, loop: Double = 0.0) =
            ClimaTechValues.Hvac(1234.0, 2.25, cooling, 4.0, Double.NaN, conditioning, loop)

        context("a ZOE") {
            should("show one decimal and the status texts") {
                val state = ClimaTechViewModel.reduce(ClimaTechState(Car.ZOE_R90), hvac(1.0, 1.0, 1.0), lists)

                state.rows.map { it.value } shouldBe listOf("1234.0", "2.3", "Cooling", "4.0", "NaN", "Heating", "AC")
            }

            should("keep the last status text for a value outside its list") {
                val before = ClimaTechViewModel.reduce(ClimaTechState(Car.ZOE_R90), hvac(1.0), lists)

                ClimaTechViewModel.reduce(before, hvac(7.0), lists).rows[2].value shouldBe "Cooling"
            }

            should("label the power row by the car") {
                ClimaTechState(Car.ZOE_R90).rows[1].label shouldBe R.string.label_DcPwr
                ClimaTechState(Car.ZOE_PH2).rows[1].label shouldBe R.string.label_ThermalComfortPower
                ClimaTechState(Car.ZOE_PH2).rows.map { it.value }.toSet() shouldBe setOf("-")
            }
        }

        context("a Spring") {
            should("format the readings as ClimaTechActivity.showSpringField") {
                ClimaTechViewModel.springText(FieldReading(Double.NaN, 1)) shouldBe "-"
                ClimaTechViewModel.springText(FieldReading(1.0, 0, "1:Enable")) shouldBe "Enable"
                ClimaTechViewModel.springText(FieldReading(5.0, 0, "")) shouldBe ""
                ClimaTechViewModel.springText(FieldReading(341.24, 1)) shouldBe "341.2"
            }

            should("fill the Spring table in the order of its fields") {
                runTest {
                    val obd = FakeObdRepository().apply { emit(mapOf(ObserveClimaTechUseCase.CLIM_BLOWER_SPEED to 30.0)) }
                    val viewModel = ClimaTechViewModel(ObserveClimaTechUseCase(obd) { Car.SPRING }, Car.SPRING, lists)

                    val state = viewModel.state.first { it.values != null }

                    state.rows.size shouldBe ObserveClimaTechUseCase.SPRING_FIELDS.size
                    state.rows[1] shouldBe ClimaRow(R.string.label_ClimBlowerSpeed, "30")
                    // a field the car does not answer keeps the dash
                    state.rows[0].value shouldBe "-"
                }
            }
        }
    })
