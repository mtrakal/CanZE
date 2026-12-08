package lu.fisch.canze.domain.heatmap

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.shouldBeNaN
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.obd.FakeObdRepository

class ObserveCompartmentTemperaturesUseCaseTest :
    ShouldSpec({
        should("read the 12 compartments every 5 s") {
            val obd = FakeObdRepository().apply {
                emit(mapOf(Sid.Preamble_CompartmentTemperatures + "32" to 14.0, Sid.Preamble_CompartmentTemperatures + "296" to 18.0))
            }

            val temperatures = ObserveCompartmentTemperaturesUseCase(obd)().first()

            temperatures.size shouldBe 12
            temperatures[0] shouldBe 14.0
            temperatures[11] shouldBe 18.0
            temperatures[1].shouldBeNaN()
            obd.intervals shouldBe listOf(5_000)
            obd.observed.single().last() shouldBe "7bb.6104.296"
        }
    })
