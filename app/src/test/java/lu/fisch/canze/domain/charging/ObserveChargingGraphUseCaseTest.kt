package lu.fisch.canze.domain.charging

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.shouldBeNaN
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lu.fisch.canze.domain.obd.FakeObdRepository

class ObserveChargingGraphUseCaseTest :
    ShouldSpec({
        should("map the fields to the values") {
            val obd = FakeObdRepository().apply {
                emit(
                    mapOf(
                        ObserveChargingGraphUseCase.PILOT_CURRENT to 32.0,
                        ObserveChargingGraphUseCase.CHARGING_POWER to 21.5,
                        ObserveChargingGraphUseCase.MAX_CHARGING_POWER to 40.0,
                        ObserveChargingGraphUseCase.AVAILABLE_ENERGY to 12.3,
                        ObserveChargingGraphUseCase.BATTERY_TEMPERATURE to 18.0,
                    ),
                )
            }

            val values = ObserveChargingGraphUseCase(obd)().first()

            values.pilotCurrent shouldBe 32.0
            values.chargingPower shouldBe 21.5
            values.maxChargingPower shouldBe 40.0
            values.dcChargingPower.shouldBeNaN()
            values.availableEnergy shouldBe 12.3
            values.batteryTemperature shouldBe 18.0
        }

        should("poll at the intervals of the layout") {
            val obd = FakeObdRepository().apply { emit(emptyMap()) }

            ObserveChargingGraphUseCase(obd)().first()

            // the graphs at 10 s, the temperature (no interval in the layout) at the frame rate
            obd.observed shouldBe listOf(ObserveChargingGraphUseCase.SLOW_FIELDS, listOf("42e.44"))
            obd.intervals shouldBe listOf(10_000, 0)
        }
    })
