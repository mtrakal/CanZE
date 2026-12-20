package lu.fisch.canze.ui.range

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.range.ObserveRangeUseCase
import lu.fisch.canze.domain.range.RangeLossStore
import lu.fisch.canze.domain.range.RangeValues

@OptIn(ExperimentalCoroutinesApi::class)
class RangeViewModelTest :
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

        fun store(percent: Int) = mockk<RangeLossStore>(relaxUnitFun = true) { every { load() } returns percent }

        context("the range texts") {
            should("compute worst - average with loss - best as RangeActivity") {
                runTest {
                    val obd = FakeObdRepository().apply {
                        emit(
                            mapOf(
                                ObserveRangeUseCase.RANGE_ESTIMATE to 151.26,
                                ObserveRangeUseCase.AVAILABLE_ENERGY to 30.0,
                                ObserveRangeUseCase.AVERAGE_CONSUMPTION to 15.0,
                                ObserveRangeUseCase.WORST_AVERAGE_CONSUMPTION to 20.0,
                                ObserveRangeUseCase.BEST_AVERAGE_CONSUMPTION to 12.0,
                            ),
                        )
                    }

                    val state = RangeViewModel(
                        ObserveRangeUseCase(obd),
                        store(10),
                        dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
                    ).state.first {
                        it.values !=
                            null
                    }

                    state.carRange shouldBe "151.3"
                    // 30 / 15 * 100 = 200 minus 10 % loss
                    state.canzeRange shouldBe "150.0 - 180.0 - 250.0"
                    state.lossText shouldBe "10%"
                    state.lossProgress shouldBe 60
                }
            }

            should("collect range and energy on the ViewModel clock") {
                runTest {
                    var now = 3_000L
                    val obd = FakeObdRepository().apply {
                        emit(mapOf(ObserveRangeUseCase.RANGE_ESTIMATE to 150.0, ObserveRangeUseCase.AVAILABLE_ENERGY to 30.0))
                    }
                    val viewModel =
                        RangeViewModel(ObserveRangeUseCase(obd), store(10), clock = { now }, dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()))

                    val first = viewModel.state.first { it.history.range.isNotEmpty() }.history
                    first.range shouldBe listOf(3_000L to 150.0)
                    first.energy shouldBe listOf(3_000L to 30.0)
                    now = 5_000
                    obd.emit(mapOf(ObserveRangeUseCase.RANGE_ESTIMATE to 149.0))
                    viewModel.state.first { it.history.range.size == 2 }.history.nowMs shouldBe 5_000
                }
            }

            should("show a dash and zeros before the first value") {
                val state = RangeViewModel(
                    ObserveRangeUseCase(FakeObdRepository()),
                    store(10),
                    dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
                ).state.value

                state.carRange shouldBe "-"
                state.canzeRange shouldBe "0.0 - 0.0 - 0.0"
            }

            should("show NaN without values from the car") {
                runTest {
                    val obd = FakeObdRepository().apply { emit(emptyMap()) }

                    val state = RangeViewModel(
                        ObserveRangeUseCase(obd),
                        store(10),
                        dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
                    ).state.first {
                        it.values !=
                            null
                    }

                    state.carRange shouldBe "NaN"
                    state.canzeRange shouldBe "NaN - NaN - NaN"
                }
            }
        }

        context("the loss") {
            should("put the seek bar at the stored loss, clamped to its range") {
                RangeViewModel.initialProgress(10) shouldBe 60
                RangeViewModel.initialProgress(-50) shouldBe 0
                RangeViewModel.initialProgress(80) shouldBe 100
            }

            should("store the loss of a moved seek bar, rounded down as before") {
                runTest {
                    val lossStore = store(10)
                    val obd = FakeObdRepository().apply { emit(emptyMap()) }
                    val viewModel = RangeViewModel(ObserveRangeUseCase(obd), lossStore, dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()))

                    viewModel.onIntent(RangeIntent.SetLoss(79))

                    // (79 - 50) / 100.0 * 100 is 28.999…
                    verify { lossStore.save(28) }
                    viewModel.state.first { it.lossProgress == 79 }.lossText shouldBe "29%"
                }
            }

            should("apply the loss to the average range only") {
                val values = RangeValues(0.0, 20.0, 10.0, 20.0, 10.0)

                RangeViewModel.canzeRangeText(values, 0.5) shouldBe "100.0 - 100.0 - 200.0"
            }
        }
    })
