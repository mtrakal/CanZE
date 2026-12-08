package lu.fisch.canze.domain.charging

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.FakeObdRepository

class ObserveChargingHistoryUseCaseTest :
    ShouldSpec({
        should("read the sessions newest first") {
            val obd = FakeObdRepository().apply {
                emit(
                    mapOf(
                        Sid.Preamble_KM + "240" to 12_345.0,
                        Sid.Preamble_END + "96" to 1.0,
                        Sid.Preamble_TYP + "96" to 2.0,
                        Sid.Preamble_SOC + "168" to 99.0,
                        Sid.Preamble_TMP + "96" to 21.0,
                        Sid.Preamble_DUR + "168" to 300.0,
                        Sid.Preamble_KM + "24" to 1_000.0,
                        Sid.Preamble_DUR + "24" to 60.0,
                        Sid.Total_kWh to 5_000.0,
                        Sid.Total_Spring_Regen_kWh to 400.0,
                    ),
                )
            }

            val history = ObserveChargingHistoryUseCase(obd) { Car.SPRING }().first()

            history.sessions[0] shouldBe ChargingSession(12_345.0, 1.0, 2.0, 99.0, 21.0, 300.0)
            history.sessions[9].odometer shouldBe 1_000.0
            history.sessions[9].duration shouldBe 60.0
            history.totalKwh shouldBe 5_000.0
            history.regenKwh shouldBe 400.0
        }

        should("poll every field at the frame rate") {
            val obd = FakeObdRepository().apply { emit(emptyMap()) }

            ObserveChargingHistoryUseCase(obd) { Car.ZOE_PH2 }().first()

            obd.intervals shouldBe listOf(0)
            obd.observed.single() shouldHaveSize 10 * 6 + 4
            obd.observed.single().last() shouldBe Sid.Total_Regen_kWh
        }

        should("have no regenerated energy on a phase 1") {
            val obd = FakeObdRepository().apply { emit(mapOf(Sid.Total_Regen_kWh to 1.0, Sid.Total_Spring_Regen_kWh to 2.0)) }

            val history = ObserveChargingHistoryUseCase(obd) { Car.ZOE_Q90 }().first()

            history.regenKwh.shouldBeNull()
            obd.observed.single() shouldNotContain Sid.Total_Regen_kWh
        }
    })
