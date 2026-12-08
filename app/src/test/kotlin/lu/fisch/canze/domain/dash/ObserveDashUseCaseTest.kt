package lu.fisch.canze.domain.dash

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.shouldBeNaN
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lu.fisch.canze.domain.obd.FakeObdRepository

class ObserveDashUseCaseTest :
    ShouldSpec({
        should("map the fields to the values") {
            val obd = FakeObdRepository().apply {
                emit(
                    mapOf(
                        ObserveDashUseCase.POSITIVE_TORQUE to 210.0,
                        ObserveDashUseCase.NEGATIVE_TORQUE to 30.0,
                        ObserveDashUseCase.POTENTIAL_RESISTIVE_TORQUE to -800.0,
                        ObserveDashUseCase.SPEED to 50.0,
                    ),
                )
            }

            val values = ObserveDashUseCase(obd)().first()

            values.positiveTorque shouldBe 210.0
            values.negativeTorque shouldBe 30.0
            values.potentialResistiveTorque shouldBe -800.0
            values.speed shouldBe 50.0
            values.power.shouldBeNaN()
        }

        should("poll at the intervals of the activity") {
            val obd = FakeObdRepository().apply { emit(emptyMap()) }

            ObserveDashUseCase(obd)().first()

            // the potential resistive torque every 7.2 s, the torques and the tachos at the frame rate
            obd.observed shouldBe listOf(listOf("1f8.16"), listOf("800.610b.24", "800.610c.24"), ObserveDashUseCase.TACHOS)
            obd.intervals shouldBe listOf(7_200, 0, 0)
        }
    })
