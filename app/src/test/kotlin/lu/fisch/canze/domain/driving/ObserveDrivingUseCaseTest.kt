package lu.fisch.canze.domain.driving

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lu.fisch.canze.domain.obd.FakeObdRepository

class ObserveDrivingUseCaseTest :
    ShouldSpec({
        should("map the field values") {
            val obd = FakeObdRepository().apply {
                emit(
                    mapOf(
                        ObserveDrivingUseCase.REAL_SPEED to 87.5,
                        ObserveDrivingUseCase.DC_POWER_OUT to 14.0,
                        ObserveDrivingUseCase.SOC to 64.0,
                        ObserveDrivingUseCase.EVC_ODOMETER to 12345.0,
                        ObserveDrivingUseCase.TRIP_ENERGY_B to 3.2,
                        ObserveDrivingUseCase.ECO_MODE to 1.0,
                    ),
                )
            }

            val values = ObserveDrivingUseCase(obd)().first()

            values.realSpeed shouldBe 87.5
            values.dcPowerOut shouldBe 14.0
            values.stateOfCharge shouldBe 64.0
            values.odometer shouldBe 12345.0
            values.tripEnergyB shouldBe 3.2
            values.ecoMode shouldBe 1.0
            // no value yet
            values.tripMeterB shouldBe null
        }

        should("poll at the intervals of the driving screen") {
            val obd = FakeObdRepository().apply { emit(emptyMap()) }

            ObserveDrivingUseCase(obd)().first()

            obd.observed shouldBe listOf(
                listOf("800.6109.24", "186.40", "800.610b.24", "800.610c.24", "1f8.16", "5d7.0"),
                listOf("42e.0", "654.42"),
                listOf("7ec.622006.24", "7ec.6233de.24", "7ec.6233dd.24"),
                listOf("7ec.623446.31"),
            )
            obd.intervals shouldBe listOf(0, 7_200, 6_000, 2_000)
        }
    })
