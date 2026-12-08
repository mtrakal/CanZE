package lu.fisch.canze.domain.alldata

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdResponse

/** `AllDataActivity`'s query over a mocked [AllDataSource] and the fake OBD repository. */
class QueryAllDataUseCaseTest :
    ShouldSpec({
        val evc = QueryEcu("EVC", "Electric Vehicle Controller", 946, 0x7ec, "50c0", sessionRequired = false)
        val bcb = QueryEcu("BCB", "Charger", 1, 0x793, "5003", sessionRequired = true)

        fun frame(canId: Int, responseId: String?, subframe: Boolean = true): EcuFrame = object : EcuFrame {
            override val id = FrameId(canId, responseId)
            override val isSubframe = subframe

            override fun fieldLines(error: String) = listOf("${Integer.toHexString(canId)}.$responseId,field,${error.ifEmpty { "1.0" }},")
        }

        fun source(frames: List<EcuFrame>, loads: Boolean = true, initialises: Boolean = true, ph2: Boolean = false): AllDataSource =
            mockk(relaxed = true) {
                every { loadEcu(any()) } returns loads
                every { initDevice() } returns initialises
                every { frames() } returns frames
                every { hasField(any()) } returns true
                every { hasFrame(any()) } returns true
                every { isPh2 } returns ph2
            }

        suspend fun run(useCase: QueryAllDataUseCase, ecu: QueryEcu) = mutableListOf<AllDataStep>().also { steps -> useCase(ecu) { steps += it } }

        should("read the subframes and skip DTC requests, mode controls and whole frames") {
            val frames = listOf(
                frame(0x7ec, "622002"),
                frame(0x7ec, "5902ff"),
                frame(0x7ec, "6180", subframe = false),
                frame(0x7ec, null),
                frame(0x7ec, "623203"),
            )
            val obd = FakeObdRepository().apply {
                answers[FrameId(0x7ec, "622002")] = ObdResponse.Data("622002ff")
                answers[FrameId(0x7ec, "623203")] = ObdResponse.Data("623203ff")
            }

            val steps = run(QueryAllDataUseCase(source(frames), obd), evc)

            steps shouldBe listOf(
                AllDataStep.Started(evc),
                AllDataStep.Initialising,
                AllDataStep.Ready(evc),
                AllDataStep.Fields(listOf("7ec.622002,field,1.0,")),
                AllDataStep.Fields(listOf("7ec.623203,field,1.0,")),
                AllDataStep.Finished,
            )
            obd.requests shouldBe listOf(FrameId(0x7ec, "622002"), FrameId(0x7ec, "623203"))
        }

        should("print the error for each field, initialise again unless the ECU said no") {
            val frames = listOf(frame(0x7ec, "622002"), frame(0x7ec, "623203"))
            val obd = FakeObdRepository().apply {
                answers[FrameId(0x7ec, "622002")] = ObdResponse.Error(QueryAllDataUseCase.NEGATIVE_RESPONSE)
                answers[FrameId(0x7ec, "623203")] = ObdResponse.Error("-E-timeout")
            }
            val source = source(frames)

            val steps = run(QueryAllDataUseCase(source, obd), evc)

            steps.filterIsInstance<AllDataStep.Fields>() shouldBe listOf(
                AllDataStep.Fields(listOf("7ec.622002,field,${QueryAllDataUseCase.NEGATIVE_RESPONSE},")),
                AllDataStep.Fields(listOf("7ec.623203,field,-E-timeout,")),
            )
            // once before the frames, once after the timeout
            verify(exactly = 2) { source.initDevice() }
        }

        should("stop reading the frames when the dongle cannot be initialised again") {
            val frames = listOf(frame(0x7ec, "622002"), frame(0x7ec, "623203"))
            val obd = FakeObdRepository()
            val source = source(frames).also { every { it.initDevice() } returnsMany listOf(true, false) }

            val steps = run(QueryAllDataUseCase(source, obd), evc)

            steps.takeLast(2) shouldBe listOf(AllDataStep.ReinitFailed, AllDataStep.Finished)
            obd.requests shouldBe listOf(FrameId(0x7ec, "622002"))
        }

        should("end without definitions or without a dongle") {
            run(QueryAllDataUseCase(source(emptyList(), loads = false), FakeObdRepository()), evc) shouldBe
                listOf(AllDataStep.Started(evc), AllDataStep.NoDefinitions)
            run(QueryAllDataUseCase(source(emptyList(), initialises = false), FakeObdRepository()), evc) shouldBe
                listOf(AllDataStep.Started(evc), AllDataStep.Initialising, AllDataStep.InitFailed)
        }

        should("start the session and keep it alive every 3 seconds") {
            var time = 10_000L
            val frames = listOf(frame(0x793, "622002"), frame(0x793, "622003"), frame(0x793, "622004"))
            val obd = FakeObdRepository().apply {
                answers[FrameId(0x793, "5003")] = ObdResponse.Data("5003")
                answers[FrameId(0x793, "622002")] = ObdResponse.Data("622002")
                answers[FrameId(0x793, "622003")] = ObdResponse.Data("622003")
            }
            val useCase = QueryAllDataUseCase(source(frames), obd) { time }

            // the time moves on by 2 s with each frame
            val steps = mutableListOf<AllDataStep>()
            useCase(bcb) {
                steps += it
                if (it is AllDataStep.Fields) time += 2_000
            }

            steps[3] shouldBe AllDataStep.SessionStarting
            // session start, keepalive (due right away), frame, frame, keepalive (3 s later), frame
            obd.requests shouldBe listOf(
                FrameId(0x793, "5003"),
                FrameId(0x793, "5003"),
                FrameId(0x793, "622002"),
                FrameId(0x793, "622003"),
                FrameId(0x793, "5003"),
                FrameId(0x793, "622004"),
            )
        }

        should("report a session that did not start") {
            val obd = FakeObdRepository().apply { answers[FrameId(0x793, "5003")] = ObdResponse.Data("7f1022") }

            run(QueryAllDataUseCase(source(emptyList()), obd), bcb)[4] shouldBe AllDataStep.SessionNotStarted("unexpected result [7f1022]")

            val noField = source(emptyList()).also { every { it.hasField("793.5003.0") } returns false }
            run(QueryAllDataUseCase(noField, obd), bcb)[4] shouldBe AllDataStep.NoSessionField
        }

        should("read the free frames of the free fields ECU") {
            val ffc = QueryEcu("FFC", "Free fields", 9998, QueryAllDataUseCase.FREE_FIELDS_ECU, "50c0", sessionRequired = false)
            val obd = FakeObdRepository().apply { answers[FrameId(0x801, "6180")] = ObdResponse.Data("6180") }

            run(QueryAllDataUseCase(source(listOf(frame(0x801, "6180", subframe = false))), obd), ffc)

            obd.requests shouldBe listOf(FrameId(0x801, "6180"))
        }
    })
