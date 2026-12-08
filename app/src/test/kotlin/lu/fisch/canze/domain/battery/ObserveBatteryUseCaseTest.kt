package lu.fisch.canze.domain.battery

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.doubles.shouldBeNaN
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.FakeObdRepository

/** The template for use case tests: Kotest `ShouldSpec` over a fake repository. */
class ObserveBatteryUseCaseTest :
    ShouldSpec({
        context("the battery status") {
            should("map the field values") {
                val obd = FakeObdRepository()
                val cells = ObserveBatteryUseCase.cellVoltageSids(Car.ZOE_R90)
                obd.emit(
                    mapOf(
                        ObserveBatteryUseCase.STATE_OF_HEALTH to 94.0,
                        ObserveBatteryUseCase.REAL_SOC to 81.5,
                        ObserveBatteryUseCase.USER_SOC to 80.0,
                        cells.first() to 3.91,
                        cells.last() to 3.89,
                        ObserveBatteryUseCase.MODULE_TEMPERATURES[11] to 17.0,
                        ObserveBatteryUseCase.SERIAL to 0x1A2B.toDouble(),
                    ),
                )

                val status = ObserveBatteryUseCase(obd) { Car.ZOE_R90 }().first()

                status.stateOfHealth shouldBe 94.0
                status.realStateOfCharge shouldBe 81.5
                status.userStateOfCharge shouldBe 80.0
                status.cellVoltages shouldHaveSize 96
                status.cellVoltages.first() shouldBe 3.91
                status.cellVoltages.last() shouldBe 3.89
                status.cellVoltages[1].shouldBeNaN()
                status.moduleTemperatures shouldHaveSize 12
                status.moduleTemperatures[11] shouldBe 17.0
                status.serial shouldBe BatterySerial.Number(0x1A2B)
            }

            should("show 0 as serial before a value arrives, as before") {
                val obd = FakeObdRepository().apply { emit(emptyMap()) }

                ObserveBatteryUseCase(obd) { Car.ZOE_Q210 }().first().serial shouldBe BatterySerial.Number(0)
            }

            should("have 72 cells and a text serial on a Spring") {
                val obd = FakeObdRepository().apply {
                    emit(emptyMap())
                    emitText(mapOf(ObserveBatteryUseCase.SERIAL to "UU1DBG002TEST"))
                }

                val status = ObserveBatteryUseCase(obd) { Car.SPRING }().first()

                status.cellVoltages shouldHaveSize 72
                obd.observed.flatten() shouldHaveSize 1 + 1 + 2 + 72 + 12
                status.serial shouldBe BatterySerial.Text("UU1DBG002TEST")
            }
        }

        context("polling") {
            should("use the intervals of the battery screen") {
                val obd = FakeObdRepository().apply { emit(emptyMap()) }

                ObserveBatteryUseCase(obd) { Car.ZOE_PH2 }().first()

                // serial 60 s, then state of health, state of charge, cells, temperatures
                obd.intervals shouldBe listOf(60_000, 10_000, 2_000, 10_000, 10_000)
            }

            should("follow the frame layout with the cell SIDs") {
                val cells = ObserveBatteryUseCase.cellVoltageSids(Car.ZOE_PH2)

                cells[0] shouldBe "7bb.6141.16"
                cells[61] shouldBe "7bb.6141.992"
                cells[62] shouldBe "7bb.6142.16"
                cells[95] shouldBe "7bb.6142.544"
            }
        }
    })
