package lu.fisch.canze.domain.braking

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.shouldBeNaN
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.ObdRepository

class ObserveBrakingUseCaseTest :
    ShouldSpec({
        should("map the torques") {
            val obd = FakeObdRepository().apply {
                emit(
                    mapOf(
                        ObserveBrakingUseCase.TOTAL_POTENTIAL_RESISTIVE_WHEELS_TORQUE to -800.0,
                        ObserveBrakingUseCase.FRICTION_TORQUE to 120.0,
                    ),
                )
            }

            val torques = ObserveBrakingUseCase(obd)().first()

            torques.potentialResistive shouldBe -800.0
            torques.friction shouldBe 120.0
            torques.electrical.shouldBeNaN()
        }

        should("poll the fields of the braking screen as often as they come") {
            val obd = FakeObdRepository().apply { emit(emptyMap()) }

            ObserveBrakingUseCase(obd)().first()

            obd.observed shouldBe listOf(listOf("1f8.16", "800.6101.24", "800.610a.24"))
            obd.intervals shouldBe listOf(ObdRepository.INTERVAL_FRAME_RATE)
        }
    })
