package lu.fisch.canze.devices

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldStartWith

class ElmSpeedTestTest :
    ShouldSpec({

        fun run(dongle: FakeElmDongle, monitorMs: Long = 200): List<String> {
            dongle.echo = false
            val lines = mutableListOf<String>()
            ElmSpeedTest(dongle, requests = 5, monitorMs = monitorMs).run { lines += it.trim() }
            return lines
        }

        should("time the small requests, one ati each") {
            val dongle = FakeElmDongle.genuine()

            val lines = run(dongle)

            lines[0] shouldStartWith "small: 5/5 × ati in "
            lines[0] shouldContain "requests/s"
            dongle.receivedCommands.count { it == "ati" } shouldBe 5
        }

        should("monitor the whole bus without and with spaces, with no filter") {
            val dongle = FakeElmDongle.genuine().apply { freeFrameLine = "5D7FFFF00000000" }

            val lines = run(dongle)

            lines[1] shouldStartWith "large (ats0, no spaces): 3 frames in "
            lines[1] shouldContain "no BUFFER FULL"
            lines[2] shouldStartWith "large (ats1, spaces): 3 frames in "
            dongle.receivedCommands shouldContainAll listOf("ath1", "ats0", "ats1", "atar", "atcf000", "atcm000", "atma")
            dongle.receivedCommands.count { it == "atma" } shouldBe 2
            lines.last() shouldBe "verdict: the dongle keeps up with the whole bus"
        }

        should("report a BUFFER FULL with the bytes before it") {
            val dongle = FakeElmDongle.genuine().apply {
                monitorLines = 100
                monitorEnd = "BUFFER FULL"
            }

            val lines = run(dongle, monitorMs = 5_000)

            lines[1] shouldContain "100 frames"
            lines[1] shouldContain "BUFFER FULL after"
            lines[1] shouldContain "the dongle cannot keep up"
            lines.last() shouldStartWith "verdict: "
        }

        should("say so when there is no bus traffic") {
            val dongle = FakeElmDongle.genuine().apply { monitorLines = 0 }

            val lines = run(dongle)

            lines[1] shouldStartWith "large (ats0, no spaces): no frames in 200 ms"
            lines.size shouldBe 3
        }

        should("blame the link when spaces cost frames, else the firmware") {
            val fast = ElmSpeedTest.Large("", framesPerSecond = 1000.0, bufferFull = true)

            ElmSpeedTest.verdict(fast, fast.copy(framesPerSecond = 700.0)).orEmpty() shouldContain "the link (UART/Bluetooth) is the limit"
            ElmSpeedTest.verdict(fast, fast.copy(framesPerSecond = 950.0)).orEmpty() shouldContain "the dongle firmware is the limit"
            ElmSpeedTest.verdict(fast, fast.copy(framesPerSecond = 0.0)) shouldBe null
        }
    })
