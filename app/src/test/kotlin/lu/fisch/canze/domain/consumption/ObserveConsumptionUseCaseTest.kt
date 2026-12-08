package lu.fisch.canze.domain.consumption

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.shouldBeNaN
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lu.fisch.canze.domain.obd.FakeObdRepository

class ObserveConsumptionUseCaseTest :
    ShouldSpec({
        should("map the fields to the values") {
            val obd = FakeObdRepository().apply {
                emit(
                    mapOf(
                        ObserveConsumptionUseCase.POSITIVE_TORQUE to 300.0,
                        ObserveConsumptionUseCase.POTENTIAL_RESISTIVE_TORQUE to -900.0,
                        ObserveConsumptionUseCase.INSTANT_CONSUMPTION to 14.5,
                    ),
                )
            }

            val values = ObserveConsumptionUseCase(obd)().first()

            values.positiveTorque shouldBe 300.0
            values.negativeTorque.shouldBeNaN()
            values.potentialResistiveTorque shouldBe -900.0
            values.instantConsumption shouldBe 14.5
        }

        should("poll at the intervals of ConsumptionActivity") {
            val obd = FakeObdRepository().apply { emit(emptyMap()) }

            ObserveConsumptionUseCase(obd)().first()

            obd.observed shouldBe listOf(listOf("800.610b.24", "800.610c.24", "800.6100.24"), listOf("1f8.16"))
            obd.intervals shouldBe listOf(0, 7_200)
        }
    })
