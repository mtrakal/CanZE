package lu.fisch.canze.domain.busrecord

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.dump.DumpWriter

/** Test double: a dongle that "hears" [lines] once, then waits until stopped. */
class FakeBusPort(private val lines: List<String>, override val canMonitor: Boolean = true) : BusMonitorPort {
    val calls = mutableListOf<String>()
    var ranges: List<BusRange> = emptyList()
    var problem: String? = null

    override fun stopPoller() {
        calls += "stop"
    }

    override fun startPoller() {
        calls += "start"
    }

    override fun monitor(ranges: List<BusRange>, dwellMs: Long, running: () -> Boolean, onFrame: (String) -> Unit): String? {
        this.ranges = ranges
        lines.forEach(onFrame)
        return problem
    }
}

/** Test double: the lines written, in memory. */
class MemoryDump(private val name: String? = "bus-1.txt") : DumpWriter {
    val lines = mutableListOf<String>()
    var closed = false

    override fun open(name: String): String? = this.name

    override fun write(text: String) {
        lines += text
    }

    override fun close() {
        closed = true
    }
}

class RecordBusUseCaseTest :
    ShouldSpec({
        should("write each frame with its time and id, stop the poller meanwhile and start it again") {
            val port = FakeBusPort(listOf("5D7FFFF00", "42E1F4A"))
            val dump = MemoryDump()
            val heard = mutableListOf<BusFrame>()

            val result = RecordBusUseCase(port, dump) { 1000L }.record(BusRange.ALL.take(2), 3000, { true }) { heard += it }

            result shouldBe BusRecordResult.Done("bus-1.txt", 2, null)
            dump.lines shouldBe listOf("time_ms,id,data", "1000,5D7,FFFF00", "1000,42E,1F4A")
            dump.closed shouldBe true
            heard shouldBe listOf(BusFrame(1000, 0x5d7, "FFFF00"), BusFrame(1000, 0x42e, "1F4A"))
            port.calls shouldBe listOf("stop", "start")
            port.ranges.map { it.filter to it.mask } shouldBe listOf("000" to "700", "100" to "700")
        }

        should("skip lines that are no frame and report what the dongle said") {
            val port = FakeBusPort(listOf("5D", "XYZ12", "5D7FF")).apply { problem = "BUFFERFULL" }
            val dump = MemoryDump()

            val result = RecordBusUseCase(port, dump) { 5L }.record(BusRange.ALL, 1000, { true }) {}

            result shouldBe BusRecordResult.Done("bus-1.txt", 1, "BUFFERFULL")
            dump.lines shouldBe listOf("time_ms,id,data", "5,5D7,FF")
        }

        should("write marks only while recording") {
            val dump = MemoryDump()
            lateinit var useCase: RecordBusUseCase
            val port = object : BusMonitorPort by FakeBusPort(emptyList()) {
                override fun monitor(ranges: List<BusRange>, dwellMs: Long, running: () -> Boolean, onFrame: (String) -> Unit): String? {
                    useCase.mark(1)
                    return null
                }
            }
            useCase = RecordBusUseCase(port, dump) { 7L }

            useCase.mark(0)
            useCase.record(BusRange.ALL, 1000, { true }) {}
            useCase.mark(2)

            dump.lines shouldBe listOf("time_ms,id,data", "7,MARK,1")
        }

        should("not record without a connected ELM327 or without a file, and start the poller again") {
            val noDongle = FakeBusPort(emptyList(), canMonitor = false)
            RecordBusUseCase(noDongle, MemoryDump()).record(BusRange.ALL, 1000, { true }) {} shouldBe BusRecordResult.NoDongle
            noDongle.calls shouldBe listOf("stop", "start")

            RecordBusUseCase(FakeBusPort(emptyList()), MemoryDump(name = null)).record(BusRange.ALL, 1000, { true }) {} shouldBe BusRecordResult.NoFile
        }

        should("cover every 11 bit id with the eight blocks") {
            BusRange.ALL.map { it.first to it.last } shouldBe (0 until 8).map { it * 0x100 to it * 0x100 + 0xff }
        }
    })
