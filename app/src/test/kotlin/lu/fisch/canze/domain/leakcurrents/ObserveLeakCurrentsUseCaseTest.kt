package lu.fisch.canze.domain.leakcurrents

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.shouldBeNaN
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lu.fisch.canze.domain.obd.FakeObdRepository

class ObserveLeakCurrentsUseCaseTest :
    ShouldSpec({
        should("map the fields to the currents") {
            val obd = FakeObdRepository().apply {
                emit(mapOf(ObserveLeakCurrentsUseCase.DC to 1.5, ObserveLeakCurrentsUseCase.EXTRA_HIGH_FREQUENCY to 120.0))
            }

            val currents = ObserveLeakCurrentsUseCase(obd)().first()

            currents.dc shouldBe 1.5
            currents.lowFrequency.shouldBeNaN()
            currents.highFrequency.shouldBeNaN()
            currents.extraHighFrequency shouldBe 120.0
        }

        should("keep the charger awake as the activity did") {
            val obd = FakeObdRepository().apply { emit(emptyMap()) }

            ObserveLeakCurrentsUseCase(obd)().first()

            // tester session once, tester present every 1.5 s, the currents at the frame rate
            obd.observed shouldBe listOf(listOf("793.50c0.0"), listOf("793.7e01.0"), ObserveLeakCurrentsUseCase.CURRENTS)
            obd.intervals shouldBe listOf(-2, 1_500, 0)
        }
    })
