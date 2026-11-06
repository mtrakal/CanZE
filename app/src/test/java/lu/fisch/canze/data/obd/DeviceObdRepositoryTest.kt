package lu.fisch.canze.data.obd

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Message
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.logging.RecordingLogger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceObdRepositoryTest {

    /** Records which fields the repository asks to be polled. */
    private class FakeDevice : Device() {
        val polled = java.util.Collections.synchronizedList(mutableListOf<String>())
        val removed = java.util.Collections.synchronizedList(mutableListOf<String>())

        override fun addActivityField(field: Field, interval: Int) {
            polled += "${field.sID}@$interval"
        }

        override fun removeActivityField(field: Field) {
            removed += field.sID
        }

        override fun requestFreeFrame(frame: Frame): Message = throw UnsupportedOperationException()

        override fun requestIsoTpFrame(frame: Frame): Message = throw UnsupportedOperationException()

        override fun initDevice(toughness: Int) = false

        override fun initDevice(toughness: Int, retries: Int) = false
    }

    private val frame = Frame(0x7ec, 0, null, "622002", null)
    private val soc = field("7ec.622002.24", "622002")
    private val temperature = field("7ec.622002.32", "622002")
    private val missing = field("7ec.999999.0", "999999")
    private val fields = listOf(soc, temperature, missing).associateBy { it.sID }
    private val device = FakeDevice()
    private val repository = DeviceObdRepository({ device }, { fields[it.lowercase()] }, RecordingLogger())

    private fun field(sid: String, responseId: String) =
        Field(sid, frame, 24, 31, 1.0, 0, 0, "%", responseId, 0, sid, "")

    /** Collects on another thread; returns the received maps and the collecting job. */
    private fun kotlinx.coroutines.CoroutineScope.collect(vararg sids: String, intervalMs: Int = 0): Pair<Channel<Map<String, Double>>, Job> {
        val received = Channel<Map<String, Double>>(Channel.UNLIMITED)
        val job = launch(Dispatchers.Default) { repository.observe(sids.toList(), intervalMs).collect { received.send(it) } }
        return received to job
    }

    private suspend fun waitUntil(condition: () -> Boolean) = withTimeout(2000) {
        while (!condition()) delay(5)
    }

    private suspend fun Channel<Map<String, Double>>.awaitMatching(test: (Map<String, Double>) -> Boolean) =
        withTimeout(2000) {
            var map = receive()
            while (!test(map)) map = receive()
            map
        }

    @Test
    fun emitsTheCurrentValuesFirst_keyedAsRequested_withoutUnknownOrUnavailableFields() = runBlocking {
        soc.setValue(55.0)
        val (received, job) = collect("7EC.622002.24", "7ec.622002.32", "7ec.000000.0", "7ec.999999.0")

        val first = withTimeout(2000) { received.receive() }
        job.cancel()

        assertEquals(listOf("7EC.622002.24", "7ec.622002.32"), first.keys.toList())
        assertEquals(55.0, first.getValue("7EC.622002.24"), 0.0)
        assertTrue(first.getValue("7ec.622002.32").isNaN())
    }

    @Test
    fun whileCollected_theFieldsArePolledAndEveryUpdateIsEmitted() = runBlocking {
        val (received, job) = collect("7ec.622002.24", "7ec.622002.32", intervalMs = 5000)
        waitUntil { device.polled.size == 2 }

        assertEquals(listOf("7ec.622002.24@5000", "7ec.622002.32@5000"), device.polled.toList())
        temperature.setValue(21.0)
        val update = received.awaitMatching { it["7ec.622002.32"] == 21.0 }
        job.cancel()

        assertTrue(update.containsKey("7ec.622002.24"))
    }

    @Test
    fun cancelling_unregistersTheFieldsAndTheListener() = runBlocking {
        val (_, job) = collect("7ec.622002.24")
        waitUntil { device.polled.size == 1 }

        job.cancel()
        waitUntil { device.removed.size == 1 }

        assertEquals(listOf("7ec.622002.24"), device.removed.toList())
        assertTrue(soc.fieldListeners.isEmpty())
    }

    @Test
    fun aFieldObservedTwice_staysPolledUntilTheLastCollectorStops() = runBlocking {
        val (_, first) = collect("7ec.622002.24")
        val (_, second) = collect("7ec.622002.24", "7ec.622002.32")
        waitUntil { device.polled.size == 3 }

        first.cancel()
        waitUntil { soc.fieldListeners.size == 1 }
        assertTrue(device.removed.isEmpty())

        second.cancel()
        waitUntil { device.removed.size == 2 }
        assertEquals(setOf("7ec.622002.24", "7ec.622002.32"), device.removed.toSet())
    }
}
