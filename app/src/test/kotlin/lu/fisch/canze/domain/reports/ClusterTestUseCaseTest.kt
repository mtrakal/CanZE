package lu.fisch.canze.domain.reports

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import lu.fisch.canze.domain.ddt.DdtRequestUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

class ClusterTestUseCaseTest :
    ShouldSpec({
        fun obd() = FakeObdRepository().apply { answers[FrameId(0x763, "50c0")] = ObdResponse.Data("50c0") }

        should("open a session, then switch the lamps on") {
            val obd = obd()
            obd.answers[FrameId(0x763, "70012001")] = ObdResponse.Data("700100")

            ClusterTestUseCase(DdtRequestUseCase(obd)).start(ClusterTest.LAMPS).shouldBeNull()

            obd.requests shouldBe listOf(FrameId(0x763, "50c0"), FrameId(0x763, "70012001"))
        }

        should("open a session again, then release the output on stop") {
            val obd = obd()
            obd.answers[FrameId(0x763, "700411")] = ObdResponse.Data("7004")

            ClusterTestUseCase(DdtRequestUseCase(obd)).stop(ClusterTest.DISPLAY).shouldBeNull()

            obd.requests shouldBe listOf(FrameId(0x763, "50c0"), FrameId(0x763, "700411"))
        }

        should("report a refused session without commanding anything") {
            val obd = FakeObdRepository()
            obd.answers[FrameId(0x763, "50c0")] = ObdResponse.Data("7f1022")

            ClusterTestUseCase(DdtRequestUseCase(obd)).start(ClusterTest.BUZZER).orEmpty() shouldStartWith "session"

            obd.requests shouldBe listOf(FrameId(0x763, "50c0"))
        }
    })
