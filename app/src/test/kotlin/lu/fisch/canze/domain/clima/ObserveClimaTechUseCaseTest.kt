package lu.fisch.canze.domain.clima

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.shouldBeNaN
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.flow.first
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.FakeObdRepository

class ObserveClimaTechUseCaseTest :
    ShouldSpec({
        context("a ZOE") {
            should("map the HVAC fields") {
                val obd = FakeObdRepository().apply {
                    emit(
                        mapOf(
                            ObserveClimaTechUseCase.ENGINE_FAN_SPEED to 40.0,
                            ObserveClimaTechUseCase.DC_POWER_OUT to 1.5,
                            ObserveClimaTechUseCase.COOLING_STATE to 2.0,
                            ObserveClimaTechUseCase.PRESSURE to 8.5,
                        ),
                    )
                }

                val values = ObserveClimaTechUseCase(obd) { Car.ZOE_R90 }().first()

                values.shouldBeInstanceOf<ClimaTechValues.Hvac>()
                values.engineFanSpeed shouldBe 40.0
                values.climatePower shouldBe 1.5
                values.coolingState shouldBe 2.0
                values.pressure shouldBe 8.5
                values.loopMode.shouldBeNaN()
            }

            should("poll at the intervals of ClimaTechActivity, the thermal comfort power on a Ph2") {
                val obd = FakeObdRepository().apply { emit(emptyMap()) }

                ObserveClimaTechUseCase(obd) { Car.ZOE_PH2 }().first()

                obd.observed shouldBe listOf(
                    listOf("42e.20", "430.38", "432.36", "42a.48", "764.6143.88"),
                    listOf("430.40"),
                    listOf("764.6143.134"),
                )
                obd.intervals shouldBe listOf(0, 10_000, 1_000)
            }
        }

        context("a Spring") {
            should("read its EVC fields as readings every 2 s") {
                val obd = FakeObdRepository().apply { emit(mapOf(ObserveClimaTechUseCase.CLIM_BLOWER_SPEED to 30.0)) }

                val values = ObserveClimaTechUseCase(obd) { Car.SPRING }().first()

                values.shouldBeInstanceOf<ClimaTechValues.Spring>()
                values.readings.getValue(ObserveClimaTechUseCase.CLIM_BLOWER_SPEED).value shouldBe 30.0
                obd.observed shouldBe listOf(ObserveClimaTechUseCase.SPRING_FIELDS)
                obd.intervals shouldBe listOf(2_000)
            }
        }
    })
