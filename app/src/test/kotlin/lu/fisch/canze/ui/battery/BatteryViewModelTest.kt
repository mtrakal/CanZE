package lu.fisch.canze.ui.battery

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.battery.BatterySerial
import lu.fisch.canze.domain.battery.BatteryStatus
import lu.fisch.canze.domain.battery.ObserveBatteryUseCase
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.StoredHistory

/** The template for ViewModel tests: Kotest `ShouldSpec`, a fake repository behind the real use case. */
@OptIn(ExperimentalCoroutinesApi::class)
class BatteryViewModelTest :
    ShouldSpec({
        beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
        afterTest { Dispatchers.resetMain() }

        fun viewModel(obd: FakeObdRepository, car: Car) = BatteryViewModel(
            ObserveBatteryUseCase(obd) {
                car
            },
            car,
            dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
        )

        should("start the SOC plot with the stored real SOC and the user SOC stored by then") {
            val stored = StoredHistory { sid ->
                when (sid) {
                    ObserveBatteryUseCase.REAL_SOC -> listOf(1_000L to 60.0, 5_000L to 61.0)
                    ObserveBatteryUseCase.USER_SOC -> listOf(2_000L to 55.0)
                    else -> emptyList()
                }
            }

            BatteryViewModel.stored(stored, now = 10_000L).map { Triple(it.timeMs, it.real, it.user) } shouldBe
                listOf(Triple(1_000L, 60.0, Double.NaN), Triple(5_000L, 61.0, 55.0))
        }

        should("follow the values") {
            runTest {
                val obd = FakeObdRepository().apply {
                    emit(mapOf(ObserveBatteryUseCase.STATE_OF_HEALTH to 93.0, ObserveBatteryUseCase.SERIAL to 0x2B3C.toDouble()))
                }

                val state = viewModel(obd, Car.ZOE_R90).state.first { it.status != null }

                state.status?.stateOfHealth shouldBe 93.0
                state.serial shouldBe "Serial: 2B3C"
                state.car shouldBe Car.ZOE_R90
            }
        }

        should("show the text serial of a Spring") {
            runTest {
                val obd = FakeObdRepository().apply {
                    emit(emptyMap())
                    emitText(mapOf(ObserveBatteryUseCase.SERIAL to "VF1SPRING"))
                }

                viewModel(obd, Car.SPRING).state.first { it.status != null }.serial shouldBe "VF1SPRING"
            }
        }

        context("the SOC history") {
            fun status(real: Double, user: Double) = BatteryStatus(
                stateOfHealth = Double.NaN,
                realStateOfCharge = real,
                userStateOfCharge = user,
                cellVoltages = emptyList(),
                moduleTemperatures = emptyList(),
            )

            should("add a point per second at most, keeping the time of the merged point") {
                val one = BatteryViewModel.history(emptyList(), status(76.0, 72.0), now = 1_000)
                val merged = BatteryViewModel.history(one, status(76.5, 72.5), now = 1_500)
                val two = BatteryViewModel.history(merged, status(77.0, 73.0), now = 2_000)

                merged shouldBe listOf(SocSample(1_000, 76.5, 72.5))
                two shouldBe listOf(SocSample(1_000, 76.5, 72.5), SocSample(2_000, 77.0, 73.0))
            }

            should("skip statuses without a state of charge and drop points older than 30 minutes") {
                val start = listOf(SocSample(0, 70.0, 66.0), SocSample(60_000, 71.0, 67.0))
                val later = BatteryViewModel.HISTORY_MS + 30_000

                BatteryViewModel.history(start, status(Double.NaN, Double.NaN), now = 120_000) shouldBe start
                BatteryViewModel.history(start, status(72.0, Double.NaN), now = later) shouldBe
                    listOf(SocSample(60_000, 71.0, 67.0), SocSample(later, 72.0, Double.NaN))
            }

            should("collect the history on the ViewModel clock") {
                runTest {
                    var now = 5_000L
                    val obd = FakeObdRepository().apply { emit(mapOf(ObserveBatteryUseCase.REAL_SOC to 76.0, ObserveBatteryUseCase.USER_SOC to 72.0)) }
                    val viewModel =
                        BatteryViewModel(
                            ObserveBatteryUseCase(obd) {
                                Car.ZOE_R90
                            },
                            Car.ZOE_R90,
                            clock = { now },
                            dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
                        )

                    viewModel.state.first { it.socHistory.isNotEmpty() }.socHistory shouldBe listOf(SocSample(5_000, 76.0, 72.0))
                    now = 7_000
                    obd.emit(mapOf(ObserveBatteryUseCase.REAL_SOC to 77.0, ObserveBatteryUseCase.USER_SOC to 73.0))
                    viewModel.state.first { it.socHistory.size == 2 }.socHistory.last() shouldBe SocSample(7_000, 77.0, 73.0)
                }
            }
        }

        should("open the URI of a tapped link") {
            runTest {
                val viewModel = viewModel(FakeObdRepository(), Car.ZOE_R90)
                val effects = mutableListOf<BatteryEffect>()
                val collecting = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect { effects += it } }

                viewModel.onIntent(BatteryIntent.OpenLink("http://canze.fisch.lu/qa/"))

                effects shouldBe listOf(BatteryEffect.OpenUri("http://canze.fisch.lu/qa/"))
                collecting.cancel()
            }
        }

        should("format the serial as BatteryActivity") {
            BatteryViewModel.serialText(null) shouldBe ""
            BatteryViewModel.serialText(BatterySerial.Number(0)) shouldBe "Serial: 0"
            // the old quirk: a serial starting with 26 shows an F instead
            BatteryViewModel.serialText(BatterySerial.Number(0x261234)) shouldBe "Serial:F1234"
            BatteryViewModel.serialText(BatterySerial.Text("VIN")) shouldBe "VIN"
        }
    })
