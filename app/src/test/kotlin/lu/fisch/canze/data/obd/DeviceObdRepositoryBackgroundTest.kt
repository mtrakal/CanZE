package lu.fisch.canze.data.obd

import java.util.Collections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.withTimeout
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Message
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.logging.RecordingLogger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Android Auto: application fields, and flows that follow a new device. */
class DeviceObdRepositoryBackgroundTest {

    private class RecordingDevice(val name: String) : Device() {
        val calls: MutableList<String> = Collections.synchronizedList(mutableListOf())

        override fun addActivityField(field: Field, interval: Int) {
            calls += "activity ${field.sID}"
        }

        override fun removeActivityField(field: Field) {
            calls += "-activity ${field.sID}"
        }

        override fun addApplicationField(field: Field, interval: Int) {
            calls += "application ${field.sID}@$interval"
        }

        override fun removeApplicationField(field: Field) {
            calls += "-application ${field.sID}"
        }

        override fun requestFreeFrame(frame: Frame): Message = throw UnsupportedOperationException()

        override fun requestIsoTpFrame(frame: Frame): Message = throw UnsupportedOperationException()

        override fun initDevice(toughness: Int) = false

        override fun initDevice(toughness: Int, retries: Int) = false
    }

    private val frame = Frame(0x7ec, 0, null, "622002", null)
    private val soc = Field("7ec.622002.24", frame, 24, 31, 1.0, 0, 0, "%", "622002", 0, "soc", "")
    private val first = RecordingDevice("first")
    private val second = RecordingDevice("second")
    private val devices = MutableStateFlow<Device?>(first)
    private var hookRuns = 0
    private val repository = DeviceObdRepository(
        device = { devices.value },
        findField = { if (it == soc.sID) soc else null },
        logger = RecordingLogger(),
        devices = devices,
        afterBackgroundFieldsRemoved = { hookRuns++ },
        dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
    )

    private suspend fun waitUntil(condition: () -> Boolean) = withTimeout(2000) {
        while (!condition()) delay(5)
    }

    @Test
    fun background_usesApplicationFields_andRunsTheHookWhenTheyAreRemoved() = runBlocking {
        val job = launch(Dispatchers.Default) { repository.observeInBackground(listOf(soc.sID), 2000).collect {} }
        waitUntil { first.calls.isNotEmpty() }
        assertEquals(listOf("application 7ec.622002.24@2000"), first.calls.toList())

        job.cancel()
        waitUntil { first.calls.size == 2 }
        assertEquals("-application 7ec.622002.24", first.calls[1])
        assertEquals(1, hookRuns)
    }

    @Test
    fun aNewDevice_getsTheFieldsAndTheOldOneLosesThem() = runBlocking {
        val job = launch(Dispatchers.Default) { repository.observe(listOf(soc.sID), 0).collect {} }
        waitUntil { first.calls.isNotEmpty() }

        devices.value = second
        waitUntil { second.calls.isNotEmpty() && first.calls.size == 2 }
        job.cancel()

        assertEquals(listOf("activity 7ec.622002.24", "-activity 7ec.622002.24"), first.calls.take(2))
        assertTrue(second.calls.first() == "activity 7ec.622002.24")
        assertEquals(0, hookRuns)
    }
}
