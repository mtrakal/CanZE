package lu.fisch.canze.domain.range

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.shouldBeNaN
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lu.fisch.canze.domain.obd.FakeObdRepository

class ObserveRangeUseCaseTest :
    ShouldSpec({
        should("map the fields to the values") {
            val obd = FakeObdRepository().apply {
                emit(
                    mapOf(
                        ObserveRangeUseCase.RANGE_ESTIMATE to 150.0,
                        ObserveRangeUseCase.AVAILABLE_ENERGY to 30.0,
                        ObserveRangeUseCase.AVERAGE_CONSUMPTION to 15.0,
                        ObserveRangeUseCase.BEST_AVERAGE_CONSUMPTION to 12.0,
                    ),
                )
            }

            val values = ObserveRangeUseCase(obd)().first()

            values.rangeEstimate shouldBe 150.0
            values.availableEnergy shouldBe 30.0
            values.averageConsumption shouldBe 15.0
            values.worstAverageConsumption.shouldBeNaN()
            values.bestAverageConsumption shouldBe 12.0
        }

        should("poll at the intervals of RangeActivity") {
            val obd = FakeObdRepository().apply { emit(emptyMap()) }

            ObserveRangeUseCase(obd)().first()

            obd.observed shouldBe listOf(listOf("654.42", "427.49", "654.52"), listOf("62d.0", "62d.10"))
            obd.intervals shouldBe listOf(2_000, 8_000)
        }
    })
