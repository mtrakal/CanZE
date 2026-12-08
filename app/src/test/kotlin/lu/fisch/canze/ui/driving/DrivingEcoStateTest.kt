package lu.fisch.canze.ui.driving

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.driving.ObserveDrivingUseCase
import lu.fisch.canze.domain.driving.eco.EcoState
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.settings.SettingKeys

/** The eco state of the driving screen: smoothed power, instant power, staleness and thresholds, in virtual time. */
@OptIn(ExperimentalCoroutinesApi::class)
class DrivingEcoStateTest :
    ShouldSpec({
        val dispatcher = StandardTestDispatcher()
        beforeTest { Dispatchers.setMain(dispatcher) }
        afterTest { Dispatchers.resetMain() }

        /** One car update with [kw] as `dcPowerOut`, then [seconds] of virtual time. */
        fun TestScope.feed(obd: FakeObdRepository, kw: Double, seconds: Int) {
            repeat(seconds) {
                obd.emit(mapOf(ObserveDrivingUseCase.DC_POWER_OUT to kw))
                runCurrent()
                advanceTimeBy(ONE_SECOND_MS)
                runCurrent()
            }
        }

        context("the eco state") {
            should("settle into the band of a steady power") {
                runTest(dispatcher) {
                    val obd = FakeObdRepository()
                    val viewModel = DrivingViewModel(ObserveDrivingUseCase(obd), FakeSettingsRepository(), false) { testScheduler.currentTime }
                    backgroundScope.launch { viewModel.eco.collect {} }

                    feed(obd, 12.0, seconds = 10)

                    viewModel.eco.value.state shouldBe EcoState.ECO
                    viewModel.eco.value.instantKw shouldBe 12.0
                    (viewModel.eco.value.smoothedKw ?: Double.NaN) shouldBe (12.0 plusOrMinus 0.01)
                }
            }

            should("put the smoothed power on the dynamics scale, and drop it when the car goes silent") {
                runTest(dispatcher) {
                    val obd = FakeObdRepository()
                    val viewModel = DrivingViewModel(ObserveDrivingUseCase(obd), FakeSettingsRepository(), false) { testScheduler.currentTime }
                    backgroundScope.launch { viewModel.eco.collect {} }

                    viewModel.eco.value.dynamics shouldBe null
                    feed(obd, 40.0, seconds = 30)
                    (viewModel.eco.value.dynamics ?: Float.NaN).toDouble() shouldBe (3.0 plusOrMinus 0.01) // red at the high limit

                    advanceTimeBy(10 * ONE_SECOND_MS)
                    runCurrent()
                    viewModel.eco.value.dynamics shouldBe null
                }
            }

            should("show the instant power at once and let the smoothed power follow over seconds") {
                runTest(dispatcher) {
                    val obd = FakeObdRepository()
                    val viewModel = DrivingViewModel(ObserveDrivingUseCase(obd), FakeSettingsRepository(), false) { testScheduler.currentTime }
                    backgroundScope.launch { viewModel.eco.collect {} }
                    feed(obd, 12.0, seconds = 10)

                    // the jump: the ring shows 60 kW now, the disc moves only part of the way (EMA over about 4 s)
                    obd.emit(mapOf(ObserveDrivingUseCase.DC_POWER_OUT to 60.0))
                    runCurrent()

                    viewModel.eco.value.instantKw shouldBe 60.0
                    (viewModel.eco.value.smoothedKw ?: Double.NaN) shouldBeGreaterThan 12.0
                    (viewModel.eco.value.smoothedKw ?: Double.NaN) shouldBeLessThan 30.0
                    viewModel.eco.value.state shouldBe EcoState.NORMAL
                }
            }

            should("be NEUTRAL with no usable power and no instant value") {
                runTest(dispatcher) {
                    val obd = FakeObdRepository()
                    val viewModel = DrivingViewModel(ObserveDrivingUseCase(obd), FakeSettingsRepository(), false) { testScheduler.currentTime }
                    backgroundScope.launch { viewModel.eco.collect {} }

                    feed(obd, Double.NaN, seconds = 6)

                    viewModel.eco.value.state shouldBe EcoState.NEUTRAL
                    viewModel.eco.value.instantKw shouldBe null
                }
            }

            should("keep the band on an invalid sample and go NEUTRAL only after the data stopped") {
                runTest(dispatcher) {
                    val obd = FakeObdRepository()
                    val viewModel = DrivingViewModel(ObserveDrivingUseCase(obd), FakeSettingsRepository(), false) { testScheduler.currentTime }
                    backgroundScope.launch { viewModel.eco.collect {} }
                    feed(obd, 12.0, seconds = 3)

                    obd.emit(mapOf(ObserveDrivingUseCase.DC_POWER_OUT to Double.NaN))
                    runCurrent()
                    viewModel.eco.value.instantKw shouldBe null
                    viewModel.eco.value.state shouldBe EcoState.ECO

                    // no value at all for more than 5 s: the ticker decays the state
                    advanceTimeBy(6_000)
                    runCurrent()
                    viewModel.eco.value.state shouldBe EcoState.NEUTRAL
                    viewModel.eco.value.instantKw shouldBe null
                }
            }

            should("honour the stored thresholds") {
                runTest(dispatcher) {
                    val obd = FakeObdRepository()
                    val settings = FakeSettingsRepository()
                    settings.edit {
                        this[SettingKeys.ecoLimitKw] = 10
                        this[SettingKeys.highLimitKw] = 30
                    }
                    val viewModel = DrivingViewModel(ObserveDrivingUseCase(obd), settings, false) { testScheduler.currentTime }
                    backgroundScope.launch { viewModel.eco.collect {} }

                    feed(obd, 20.0, seconds = 20)

                    viewModel.eco.value.state shouldBe EcoState.NORMAL
                }
            }

            should("apply thresholds changed in the settings within a second") {
                runTest(dispatcher) {
                    val obd = FakeObdRepository()
                    val settings = FakeSettingsRepository()
                    val viewModel = DrivingViewModel(ObserveDrivingUseCase(obd), settings, false) { testScheduler.currentTime }
                    backgroundScope.launch { viewModel.eco.collect {} }
                    feed(obd, 20.0, seconds = 20)
                    viewModel.eco.value.state shouldBe EcoState.NORMAL

                    settings.edit {
                        this[SettingKeys.ecoLimitKw] = 25
                        this[SettingKeys.highLimitKw] = 40
                    }
                    feed(obd, 20.0, seconds = 3)

                    viewModel.eco.value.state shouldBe EcoState.ECO
                }
            }

            should("keep the default thresholds 15 and 40 kW") {
                runTest(dispatcher) {
                    val obd = FakeObdRepository()
                    val viewModel = DrivingViewModel(ObserveDrivingUseCase(obd), FakeSettingsRepository(), false) { testScheduler.currentTime }
                    backgroundScope.launch { viewModel.eco.collect {} }

                    feed(obd, 20.0, seconds = 20)

                    viewModel.eco.value.state shouldBe EcoState.NORMAL
                    (viewModel.eco.value.smoothedKw ?: Double.NaN) shouldBeGreaterThan 15.0
                    (viewModel.eco.value.smoothedKw ?: Double.NaN) shouldBeLessThan 40.0
                }
            }
        }

        context("the subscriptions") {
            should("subscribe to the car once for the state and the eco together") {
                runTest(dispatcher) {
                    val obd = FakeObdRepository()
                    var subscriptions = 0
                    val real = ObserveDrivingUseCase(obd)
                    val useCase = mockk<ObserveDrivingUseCase>()
                    every { useCase() } returns real().onStart { subscriptions++ }
                    val viewModel = DrivingViewModel(useCase, FakeSettingsRepository(), false) { testScheduler.currentTime }

                    backgroundScope.launch { viewModel.state.collect {} }
                    backgroundScope.launch { viewModel.eco.collect {} }
                    runCurrent()

                    subscriptions shouldBe 1
                }
            }
        }
    })

private const val ONE_SECOND_MS = 1_000L
