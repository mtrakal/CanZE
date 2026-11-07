package lu.fisch.canze.domain.charging

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.FakeObdRepository

class ObserveChargingUseCaseTest :
    ShouldSpec({
        should("map the values, polled every 5 s") {
            val obd = FakeObdRepository().apply {
                emit(mapOf(Sid.MaxCharge to 30.0, Sid.AvailableChargingPower to 22.0, Sid.DcPowerIn to 21.5, Sid.HvTemp to 19.0))
            }

            val status = ObserveChargingUseCase(obd) { Car.ZOE_R90 }().first()

            status.maxCharge shouldBe 30.0
            status.availableChargingPower shouldBe 22.0
            status.dcPower shouldBe 21.5
            status.hvTemperature shouldBe 19.0
            status.userSoc.shouldBeNull()
            obd.intervals shouldBe listOf(5_000)
            obd.observed.single() shouldBe ObserveChargingUseCase.SIDS
        }

        should("keep the EVC session open every 2 s on a phase 2") {
            val obd = FakeObdRepository().apply { emit(emptyMap()) }

            ObserveChargingUseCase(obd) { Car.ZOE_PH2 }().first()

            // the session first, as the activity added it
            obd.observed shouldBe listOf(listOf("7ec.5003.0"), ObserveChargingUseCase.SIDS)
            obd.intervals shouldBe listOf(2_000, 5_000)
        }
    })
