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
import lu.fisch.canze.domain.clima.ObserveClimaPlotsUseCase
import lu.fisch.canze.domain.clima.ObserveClimaTechUseCase
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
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

        context("the modern plots") {
            should("collect the compressor and temperature lines on the ViewModel clock") {
                runTest {
                    var now = 5_000L
                    val obd = FakeObdRepository().apply {
                        emit(mapOf(ObserveClimaPlotsUseCase.COMPRESSOR_POWER to 1500.0, ObserveClimaPlotsUseCase.EXTERNAL to 8.0))
                    }
                    val viewModel = ClimaTechViewModel(
                        ObserveClimaTechUseCase(obd) { Car.ZOE_R90 },
                        Car.ZOE_R90,
                        lists,
                        ObserveClimaPlotsUseCase(obd) { Car.ZOE_R90 },
                        clock = { now },
                        dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
                    )

                    val first = viewModel.state.first { it.plots.compressorPower.isNotEmpty() }.plots
                    first.compressorPower shouldBe listOf(5_000L to 1500.0)
                    first.external shouldBe listOf(5_000L to 8.0)
                    first.nowMs shouldBe 5_000
                    now = 7_000
                    obd.emit(mapOf(ObserveClimaPlotsUseCase.COMPRESSOR_POWER to 0.0))
                    viewModel.state.first { it.plots.compressorPower.size == 2 }.plots.nowMs shouldBe 7_000
                }
            }

            should("not poll the compressor on a Spring and keep the plots empty without the use case") {
                runTest {
                    val obd = FakeObdRepository().apply {
                        emit(mapOf(ObserveClimaPlotsUseCase.COMPRESSOR_POWER to 1500.0, ObserveClimaPlotsUseCase.SETPOINT to 21.0))
                    }
                    val springCar = { Car.SPRING }
                    val spring =
                        ClimaTechViewModel(
                            ObserveClimaTechUseCase(obd, springCar),
                            Car.SPRING,
                            lists,
                            ObserveClimaPlotsUseCase(obd, springCar),
                            dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
                        )
                    val plots = spring.state.first { it.plots.setpoint.isNotEmpty() }.plots
                    plots.compressorPower shouldBe emptyList()

                    ClimaTechViewModel(
                        ObserveClimaTechUseCase(obd) {
                            Car.ZOE_R90
                        },
                        Car.ZOE_R90,
                        lists,
                        dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
                    )
                        .state.first { it.values != null }.plots shouldBe ClimaPlots()
                }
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
                    val viewModel =
                        ClimaTechViewModel(
                            ObserveClimaTechUseCase(obd) {
                                Car.SPRING
                            },
                            Car.SPRING,
                            lists,
                            dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
                        )

                    val state = viewModel.state.first { it.values != null }

                    state.rows.size shouldBe ObserveClimaTechUseCase.SPRING_FIELDS.size
                    state.rows[1] shouldBe ClimaRow(R.string.label_ClimBlowerSpeed, "30")
                    // a field the car does not answer keeps the dash
                    state.rows[0].value shouldBe "-"
                }
            }
        }
    })
