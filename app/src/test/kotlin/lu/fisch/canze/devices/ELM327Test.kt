package lu.fisch.canze.devices

import android.bluetooth.BluetoothSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import lu.fisch.canze.R
import lu.fisch.canze.actors.Ecu
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.domain.logging.RecordingLogger
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.RecordingUserMessages
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.interfaces.BluetoothEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

@Suppress("TooManyFunctions") // one test per dongle behaviour
class ELM327Test {
    @Test
    fun successfulInit_tellsTheUserTheDongleIsReady() {
        val messages = RecordingUserMessages()
        val elm = ELM327(FakeElmDongle.genuine(), RecordingLogger(), messages)

        assertTrue(elm.initDevice(Device.TOUGHNESS_HARD))

        // a dongle message, shown only when the toast level setting includes the dongle
        assertTrue(
            messages.messages.toString(),
            messages.messages.contains(UserMessage.Resource(R.string.message_ELMReady, MessageLevel.DONGLE)),
        )
    }

    @Test
    fun genuineElm_initialisesAndUsesAdvancedCommands() {
        val dongle = withAnswers(FakeElmDongle.genuine())
        val elm = initialised(dongle)

        val message = elm.requestIsoTpFrame(Frame(0x7ec, 0, ecu, "6180", null))

        assertFalse(message.getError(), message.isError)
        assertEquals("618001020304", message.getData())
        assertTrue(dongle.receivedCommands.contains("atfcsm1"))
        assertTrue(dongle.receivedCommands.contains("atcra7ec"))
        assertTrue(dongle.receivedCommands.contains("atfcsh7e4"))
    }

    @Test
    fun cheapClone_initialisesWithoutFlowControlCommands() {
        val dongle = withAnswers(FakeElmDongle.cheapClone())
        initialised(dongle)

        assertTrue(dongle.receivedCommands.contains("atcaf0"))
        assertTrue(dongle.receivedCommands.contains("atsp6"))
    }

    @Test
    fun cheapClone_singleFrameWithEchoSpacesAndCrLf() {
        val dongle = withAnswers(FakeElmDongle.cheapClone())
        val elm = initialised(dongle)

        val message = elm.requestIsoTpFrame(Frame(0x7ec, 0, ecu, "6180", null))

        assertFalse(message.getError(), message.isError)
        assertEquals("618001020304", message.getData())
        // ATCRA is not known, so the filter falls back to ATCF / ATCM, and no ATFCSH is sent
        assertTrue(dongle.receivedCommands.contains("atcf7ec"))
        assertTrue(dongle.receivedCommands.contains("atcm7ff"))
        assertFalse(dongle.receivedCommands.contains("atfcsh7e4"))
    }

    @Test
    fun cheapClone_multiFrame() {
        val dongle = withAnswers(FakeElmDongle.cheapClone())
        val elm = initialised(dongle)

        val message = elm.requestIsoTpFrame(Frame(0x7ec, 0, ecu, "6181", null))

        assertFalse(message.getError(), message.isError)
        assertEquals("61810102030405060708", message.getData())
    }

    @Test
    fun cheapClone_freeFrameThenIsoTpResetsFilter() {
        val dongle = withAnswers(FakeElmDongle.cheapClone())
        val elm = initialised(dongle)

        val free = elm.requestFreeFrame(Frame(0x186, 100, null, null, null))
        assertFalse(free.getError(), free.isError)
        assertEquals("123456789abcdef0", free.getData().lowercase())

        dongle.receivedCommands.clear()
        val isoTp = elm.requestIsoTpFrame(Frame(0x7ec, 0, ecu, "6180", null))
        assertFalse(isoTp.getError(), isoTp.isError)
        // ATCF/ATCM filters survive ATAR, so the ECU filter must be set again
        assertTrue(dongle.receivedCommands.contains("atcf7ec"))
    }

    @Test
    fun unknownVersionString_isAccepted() {
        val dongle = withAnswers(FakeElmDongle.cheapClone())
        dongle.version = "OBDII to RS232 Interpreter"
        initialised(dongle)
    }

    @Test
    fun connectWhenAlreadyConnected_doesNotNotifyAgain() {
        var connects = 0
        ELM327.setDirectConnectionListener(
            object : BluetoothEvent {
                override fun onBeforeConnect() = Unit

                override fun onAfterConnect(bluetoothSocket: BluetoothSocket?) {
                    connects++
                }

                override fun onBeforeDisconnect(bluetoothSocket: BluetoothSocket?) = Unit

                override fun onAfterDisconnect() = Unit
            },
        )
        try {
            val dongle = FakeElmDongle.genuine()
            dongle.connected = false
            val elm = ELM327(dongle)

            // e.g. the USB permission broadcast and onResume both connect
            assertTrue(elm.connect())
            assertTrue(elm.connect())

            assertEquals(1, connects)
        } finally {
            ELM327.setDirectConnectionListener(null)
        }
    }

    @Test
    fun connectWhileConnecting_waitsForTheRunningAttempt() {
        // screens, onResume and the USB permission result all ask for a connect: an absent
        // dongle must cost one timeout, not one per caller
        val dongle = FakeElmDongle.genuine()
        dongle.connected = false
        dongle.connectSucceeds = false
        dongle.connectDelayMs = 300
        val log = RecordingLogger()
        val elm = ELM327(dongle, log)

        val results = connectInParallel(elm, 3)

        assertEquals(1, dongle.connectCalls.get())
        results.forEach { assertFalse(it) }
        // the injected logger gets the device messages, at their level
        assertTrue(log.contains('I', "ELM327: connect already running"))
        assertTrue(log.contains('I', "ELM327: connect " + dongle.name + " > false"))
    }

    @Test
    fun release_closesTheOwnLinkAndNeverConnectsAgain() {
        // the settings switched to another dongle: the old BLE link must not stay next to the new one
        val dongle = FakeElmDongle.genuine()
        val elm = ELM327(dongle)

        elm.release()

        assertFalse(dongle.connected)
        assertFalse(elm.connect())
        assertEquals(0, dongle.connectCalls.get())
        assertTrue(elm.released)
    }

    @Test
    fun release_whileConnecting_dropsTheLinkTheConnectBrings() {
        val dongle = FakeElmDongle.genuine()
        dongle.connected = false
        dongle.connectDelayMs = 300
        val elm = ELM327(dongle)
        var result = true
        val connecting = thread { result = elm.connect() }

        Thread.sleep(50)
        elm.release()
        connecting.join()

        assertFalse(result)
        assertFalse(dongle.connected)
    }

    @Test
    fun hardResetFailure_restartsTheConnectionThroughTheInjectedRestart() {
        val dongle = FakeElmDongle.genuine()
        dongle.connected = false // the dongle went away: init fails
        val restarted = CountDownLatch(1)
        val messages = RecordingUserMessages()
        val elm = ELM327(dongle, RecordingLogger(), messages, restarted::countDown)

        assertFalse(elm.initDevice(Device.TOUGHNESS_HARD, 0))

        assertTrue("no restart", restarted.await(2, TimeUnit.SECONDS))
        assertTrue(
            messages.messages.toString(),
            messages.messages.contains(UserMessage.Resource(R.string.message_HardResetFailed, MessageLevel.DONGLE)),
        )
    }

    @Test
    fun connectAfterAFailedAttempt_triesAgain() {
        val dongle = FakeElmDongle.genuine()
        dongle.connected = false
        dongle.connectSucceeds = false
        val elm = ELM327(dongle)

        assertFalse(elm.connect())
        dongle.connectSucceeds = true // the dongle came into range
        val results = connectInParallel(elm, 2)

        assertEquals(2, dongle.connectCalls.get())
        results.forEach { assertTrue(it) }
    }

    @Test
    fun diagnostics_reportBothRequestStylesAndInitAgain() {
        val dongle = withAnswers(FakeElmDongle.cheapClone())
        val elm = initialised(dongle)
        val report = StringBuilder()

        elm.runDiagnostics { report.append(it) }

        val text = report.toString()
        assertTrue(text, text.contains("03222003: "))
        assertTrue(text, text.contains("222003: "))
        assertTrue(text, text.contains("init again: true"))
    }

    @Test
    fun measureSpeed_reportsBothTestsAndInitsAgain() {
        val dongle = FakeElmDongle.cheapClone().apply { freeFrameLine = "5D7FFFF00000000" }
        val elm = initialised(dongle)
        val report = StringBuilder()

        elm.measureSpeed { report.append(it) }

        val text = report.toString()
        assertTrue(text, text.contains("small: 50/50"))
        assertTrue(text, text.contains("large (ats0, no spaces): 3 frames"))
        assertTrue(text, text.contains("init again: true"))
        // initialised again afterwards: no ids in the answers
        assertEquals("ath0", dongle.receivedCommands.last { it.startsWith("ath") })
    }

    @Test
    fun monitorBus_listensToEachRangeWithFilterAndMaskAndInitsAgain() {
        val dongle = FakeElmDongle.cheapClone().apply { freeFrameLine = "5D7FFFF00000000" }
        val elm = initialised(dongle)
        val frames = mutableListOf<String>()
        val ranges = listOf("500" to "700", "600" to "700")
        // stops once both ranges were listened to
        val running = { dongle.receivedCommands.count { it == "atma" } < 2 || !dongle.receivedCommands.contains("atcf600") }

        val problem = elm.monitorBus(ranges, dwellMs = 50, running = running, onFrame = { frames += it })

        assertEquals(null, problem)
        assertTrue(frames.toString(), frames.isNotEmpty() && frames.all { it == "5D7FFFF00000000" })
        assertTrue(dongle.receivedCommands.containsAll(listOf("ath1", "atcf500", "atcm700", "atcf600", "atma")))
        // initialised again afterwards: no ids in the answers
        assertEquals("ath0", dongle.receivedCommands.last { it.startsWith("ath") })
    }

    @Test
    fun noAnswerToRequest_isAnError() {
        val dongle = withAnswers(FakeElmDongle.cheapClone())
        dongle.isoTpAnswers["022182"] = arrayOf("NO DATA")
        val elm = initialised(dongle)

        val message = elm.requestIsoTpFrame(Frame(0x7ec, 0, ecu, "6182", null))

        assertTrue(message.isError)
    }

    @Test
    fun lateAnswerToAnotherRequest_isAnError() {
        val dongle = withAnswers(FakeElmDongle.cheapClone())
        // speed request 222003 answered with the battery current of 223204 (seen in a car)
        dongle.isoTpAnswers["03222003"] = arrayOf("056232047FE5AAAA")
        val elm = initialised(dongle)

        val message = elm.requestIsoTpFrame(Frame(0x7ec, 0, ecu, "622003", null))

        assertTrue(message.isError)
        assertFalse(message.isError7f)
    }

    @Test
    fun answersRequest_comparesTheIdentifierOnlyWhereTheEcuEchoesIt() {
        assertTrue(ELM327.answersRequest("622003", "6220030fa0"))
        assertFalse(ELM327.answersRequest("622003", "6232047fe5"))
        assertTrue(ELM327.answersRequest("6180", "618001020304"))
        assertFalse(ELM327.answersRequest("6180", "618101020304"))
        // DTC answers carry the availability mask of the ECU, not the one of the request
        assertTrue(ELM327.answersRequest("5902ff", "5902af010203"))
        assertFalse(ELM327.answersRequest("5902ff", "6220030fa0"))
        // negative responses and frames without a response id
        assertTrue(ELM327.answersRequest("622003", "7f2231"))
        assertTrue(ELM327.answersRequest("", "0102"))
        assertTrue(ELM327.answersRequest(null, "0102"))
    }

    @Test
    fun injectRequest_keepsTheDongleConnectedWhileThePollerIsStopped() {
        // stopAndJoin used to drop a Bluetooth link, so the expert and report requests that pause the
        // poller went to a closed socket ("Problem sending atsh command", seen in a car log)
        val dongle = withAnswers(FakeElmDongle.genuine())
        val elm = initialised(dongle)

        elm.stopAndJoin()
        assertTrue(dongle.connected)

        val message = elm.injectRequest(Frame(0x7ec, 0, ecu, "6180", null))
        elm.stopAndJoin()

        assertFalse(message?.getError(), message?.isError ?: true)
        assertEquals("618001020304", message?.getData())
        assertTrue(dongle.connected)
    }

    companion object {
        private lateinit var ecu: Ecu

        @BeforeClass
        @JvmStatic
        fun setUpEcu() {
            ecu = Ecu("Test", 0, "V", 0x7ec, 0x7e4, "TST", "", "", "", false)
            Ecus.instance.add(ecu)
        }

        private fun withAnswers(dongle: FakeElmDongle): FakeElmDongle {
            // single frame: request 2180 -> 6180 01020304
            dongle.isoTpAnswers["022180"] = arrayOf("0661800102030405")
            // multi frame: request 2181 -> 10 bytes in a FIRST + one NEXT frame
            dongle.isoTpAnswers["022181"] = arrayOf("100A618101020304", "2105060708AAAAAA")
            return dongle
        }

        private fun initialised(dongle: FakeElmDongle): ELM327 {
            val elm = ELM327(dongle)
            val initialised = elm.initDevice(Device.TOUGHNESS_HARD)
            assertTrue("init failed: " + elm.lastInitProblem + " " + dongle.receivedCommands, initialised)
            return elm
        }

        private fun connectInParallel(elm: ELM327, callers: Int): BooleanArray {
            val results = BooleanArray(callers)
            val start = CountDownLatch(1)
            val threads = List(callers) { index ->
                thread {
                    try {
                        start.await()
                    } catch (_: InterruptedException) {
                        return@thread
                    }
                    results[index] = elm.connect()
                }
            }
            start.countDown()
            threads.forEach { it.join(JOIN_TIMEOUT_MS) }
            return results
        }

        private const val JOIN_TIMEOUT_MS = 5000L
    }
}
