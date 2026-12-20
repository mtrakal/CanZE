package lu.fisch.canze.data.dtc

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import lu.fisch.canze.actors.Ecu
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.dtc.Dtc
import lu.fisch.canze.domain.dtc.DtcProblem
import lu.fisch.canze.domain.dtc.DtcProgress
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

/** The steps [DeviceDtcRepository] reports while it reads or clears (the log of the DTC screen). */
class DeviceDtcRepositoryProgressTest :
    ShouldSpec({
        // EVC: no session needed, two DTC requests; BCB: needs a diagnostic session, no clear field
        val evc = Ecu("EVC", 1, "E", 0x7ec, 0x7e4, "EVC", "", "5902ff;5902aa", "5003", false)
        val bcb = Ecu("BCB", 2, "E", 0x793, 0x792, "BCB", "", "5902ff", "5003", true)

        fun definitions(fields: Set<String>, hasFiles: Boolean = true): EcuDefinitions = mockk(relaxed = true) {
            every { findEcu("EVC") } returns evc
            every { findEcu("BCB") } returns bcb
            every { loadEcu(any(), any()) } returns hasFiles
            every { hasField(any()) } answers { firstArg<String>() in fields }
            every { hasFrame(any()) } returns false
            every { isPh2 } returns false
            every { describe(any(), any()) } answers { Dtc(firstArg(), "P" + firstArg<String>(), "description", secondArg(), "flags") }
        }

        val device: Device = mockk(relaxed = true) { every { initDevice(1) } returns true }

        fun repository(obd: FakeObdRepository, definitions: EcuDefinitions) =
            DeviceDtcRepository({ device }, obd, definitions, {}, { 0L }, TestDispatcherProvider(UnconfinedTestDispatcher()))

        should("report every step of a read in order") {
            val obd = FakeObdRepository().apply {
                answers[FrameId(0x7ec, "5902ff")] = ObdResponse.Data("5902ff" + "c1178709" + "c11787zz")
            }
            val steps = mutableListOf<DtcProgress>()

            repository(obd, definitions(setOf("7ec.5902ff.16"))).read("EVC") { steps += it }

            steps shouldBe listOf(
                DtcProgress.Initialising,
                DtcProgress.Requesting("5902ff"),
                DtcProgress.Found(Dtc("c11787", "Pc11787", "description", 0x09, "flags")),
                DtcProgress.Problem(DtcProblem.Uninterpretable("c11787zz", "For input string: \"zz\" under radix 16")),
                DtcProgress.Requesting("5902aa"),
                DtcProgress.Problem(DtcProblem.NoRequestField("5902aa")),
            )
        }

        should("report the missing definitions and the session start") {
            val obd = FakeObdRepository().apply { answers[FrameId(0x793, "5003")] = ObdResponse.Error("-E-timeout") }
            val steps = mutableListOf<DtcProgress>()

            repository(obd, definitions(setOf("793.5003.0"), hasFiles = false)).read("BCB") { steps += it }

            steps shouldBe listOf(
                DtcProgress.Problem(DtcProblem.NoEcuDefinitions),
                DtcProgress.Initialising,
                DtcProgress.SessionStarting,
                DtcProgress.Problem(DtcProblem.SessionNotStarted("error result [-E-timeout]")),
            )
        }

        should("initialise twice while clearing, once without a clear field") {
            val obd = FakeObdRepository().apply { answers[FrameId(0x7ec, "54ffffff")] = ObdResponse.Data("54") }
            val repository = repository(obd, definitions(setOf("7ec.54ffffff.0")))
            val steps = mutableListOf<DtcProgress>()

            repository.clear("EVC") { steps += it }
            steps shouldBe listOf(DtcProgress.Initialising, DtcProgress.Initialising)

            steps.clear()
            repository.clear("BCB") { steps += it }
            steps shouldBe listOf(DtcProgress.Initialising)
        }
    })
