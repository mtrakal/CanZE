package lu.fisch.canze.domain.car

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

class DetectCarUseCaseTest :
    ShouldSpec({
        fun detect(obd: FakeObdRepository, connected: Boolean = true) = DetectCarUseCase(obd) { connected }

        val ph1Lbc = FrameId(0x7bb, DetectCarUseCase.IDENTIFICATION_KWP)

        should("tell a ZE40 battery from a ZOE phase 1 identification, the motor left open") {
            val obd = FakeObdRepository()
            // the identification of a ZE40 battery controller (diagnostic version 0x35), read from a car
            obd.answers[ph1Lbc] = ObdResponse.Data("61803137313352354145303330393152650a0000000002010088")

            detect(obd)() shouldBe CarDetection.Found(listOf(CarInfo.CAR_ZOE_R90.toInt(), CarInfo.CAR_ZOE_Q90.toInt()))
        }

        should("tell a ZE22 battery by a lower diagnostic version") {
            val obd = FakeObdRepository()
            obd.answers[ph1Lbc] = ObdResponse.Data("61803137313352154145303330393152085200000000020100")

            detect(obd)() shouldBe CarDetection.Found(listOf(CarInfo.CAR_ZOE_R240.toInt(), CarInfo.CAR_ZOE_Q210.toInt()))
        }

        should("find a phase 2 by its 29 bit battery controller, also when it refuses the request") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x18daf1db, DetectCarUseCase.IDENTIFICATION_UDS)] = ObdResponse.Error("-E-Message.isotp.startswith7f")

            detect(obd)() shouldBe CarDetection.Found(listOf(CarInfo.CAR_X10PH2.toInt()))
        }

        should("find a Spring by its own DC-DC converter") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x776, DetectCarUseCase.IDENTIFICATION_UDS)] = ObdResponse.Data("62f190")

            detect(obd)() shouldBe CarDetection.Found(listOf(CarInfo.CAR_SPRING.toInt()))
        }

        should("say no answer when nothing answers, and ask nothing without a connection") {
            detect(FakeObdRepository())() shouldBe CarDetection.NoAnswer

            val offline = FakeObdRepository()
            detect(offline, connected = false)() shouldBe CarDetection.NoConnection
            offline.requests.shouldBeEmpty()
        }
    })
