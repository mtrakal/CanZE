package lu.fisch.canze.devices

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldStartWith
import lu.fisch.canze.domain.elmtest.BusSpeed
import lu.fisch.canze.domain.elmtest.LinkIdentity
import lu.fisch.canze.domain.elmtest.SpeedLimit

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

            lines[3] shouldStartWith "small: 5/5 × ati in "
            lines[3] shouldContain "requests/s"
            dongle.receivedCommands.count { it == "ati" } shouldBe 5
        }

        should("monitor the whole bus without and with spaces, with no filter") {
            val dongle = FakeElmDongle.genuine().apply { freeFrameLine = "5D7FFFF00000000" }

            val lines = run(dongle)

            lines[4] shouldStartWith "large (ats0, no spaces): 3 frames in "
            lines[4] shouldContain "no BUFFER FULL"
            lines[5] shouldStartWith "large (ats1, spaces): 3 frames in "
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

            lines[4] shouldContain "100 frames"
            lines[4] shouldContain "BUFFER FULL after"
            lines[4] shouldContain "the dongle cannot keep up"
            lines.last() shouldStartWith "verdict: "
        }

        should("say so when there is no bus traffic") {
            val dongle = FakeElmDongle.genuine().apply { monitorLines = 0 }

            val lines = run(dongle)

            lines[4] shouldStartWith "large (ats0, no spaces): no frames in 200 ms"
            lines.size shouldBe 6
        }

        should("blame the link when spaces cost frames, else the firmware") {
            val fast = BusSpeed(spaces = false, frames = 1000, bytes = 17_000, ms = 1000, bufferFull = true)

            ElmSpeedTest.limit(fast, fast.copy(spaces = true, frames = 700)) shouldBe SpeedLimit.LINK
            ElmSpeedTest.limit(fast, fast.copy(spaces = true, frames = 950)) shouldBe SpeedLimit.FIRMWARE
            ElmSpeedTest.limit(fast.copy(bufferFull = false), fast.copy(spaces = true, bufferFull = false)) shouldBe SpeedLimit.KEEPS_UP
            ElmSpeedTest.limit(fast, fast.copy(spaces = true, frames = 0)) shouldBe null
        }

        should("return the measured values with the link and the dongle's version") {
            val dongle = FakeElmDongle.genuine().apply { freeFrameLine = "5D7FFFF00000000" }
            dongle.echo = false

            val speed = ElmSpeedTest(dongle, requests = 5, monitorMs = 200).run {}

            speed.link shouldBe dongle.name.substringBefore(' ')
            speed.elmVersion shouldStartWith "ELM327"
            speed.small.answered shouldBe 5
            speed.withoutSpaces.frames shouldBe 3
            speed.withSpaces.spaces shouldBe true
            speed.limit shouldBe SpeedLimit.KEEPS_UP
        }

        should("ask who the dongle is: at@1, at@2, sti and stdi (a plain ELM327 says ?)") {
            val dongle = FakeElmDongle.genuine().apply { echo = false }

            val speed = ElmSpeedTest(dongle, requests = 1, monitorMs = 50).run {}

            dongle.receivedCommands shouldContainAll listOf("at@1", "at@2", "sti", "stdi")
            speed.stVersion shouldBe "?"
            speed.stDevice shouldBe "?"
            speed.hardware shouldBe LinkIdentity()
        }
    })
