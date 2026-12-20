package lu.fisch.canze.data.obd

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import java.util.Collections
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.withTimeout
import lu.fisch.canze.AppContainer
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Message
import lu.fisch.canze.data.settings.inMemorySettings
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.coroutines.TestDispatcherProvider
import lu.fisch.canze.domain.logging.RecordingLogger

/**
 * The activity clears the polled fields of the device (`Device.clearFields`: pause, recreation on a
 * rotation to the HUD, leaving a screen) while the polling flows of the view models keep collecting.
 * The flows must register their fields again, or the screen stops getting values.
 */
class ClearedFieldsSpec :
    ShouldSpec({
        should("emit the device again after its fields were cleared") {
            val container = AppContainer({ inMemorySettings() })
            val device = RecordingDevice()
            container.device = device
            val received = Channel<Device?>(Channel.UNLIMITED)
            val job = launch { container.pollingTarget.collect { received.send(it) } }

            withTimeout(TIMEOUT) { received.receive() } shouldBeSameInstanceAs device
            device.clearFields()
            withTimeout(TIMEOUT) { received.receive() } shouldBeSameInstanceAs device
            job.cancel()
        }

        should("register the observed fields again after the device cleared them") {
            val container = AppContainer({ inMemorySettings() })
            val device = RecordingDevice()
            container.device = device
            val frame = Frame(0x7ec, 0, null, "622002", null)
            val soc = Field("7ec.622002.24", frame, 24, 31, 1.0, 0, 0, "%", "622002", 0, "7ec.622002.24", "")
            val repository = DeviceObdRepository(
                device = { container.device },
                findField = { if (it == soc.sID) soc else null },
                logger = RecordingLogger(),
                findFrame = { null },
                dispatchers = TestDispatcherProvider(UnconfinedTestDispatcher()),
                devices = container.pollingTarget,
            )
            val job = launch { repository.observe(listOf(soc.sID), 0).collect {} }
            waitUntil { device.polled.size == 1 }

            device.clearFields()
            waitUntil { device.polled.size == 2 }
            job.cancel()

            device.polled.toList() shouldBe listOf("7ec.622002.24@0", "7ec.622002.24@0")
        }
    })

private const val TIMEOUT = 2000L

private suspend fun waitUntil(condition: () -> Boolean) = withTimeout(TIMEOUT) {
    while (!condition()) delay(5)
}

/** Records the fields it is asked to poll; [clearFields] is the real one of [Device]. */
private class RecordingDevice : Device(RecordingLogger()) {
    val polled: MutableList<String> = Collections.synchronizedList(mutableListOf())

    override val isConnected: Boolean
        get() = false

    override fun addActivityField(field: Field, interval: Int) {
        polled += "${field.sID}@$interval"
    }

    override fun removeActivityField(field: Field) = Unit

    override fun requestFreeFrame(frame: Frame): Message = throw UnsupportedOperationException()

    override fun requestIsoTpFrame(frame: Frame): Message = throw UnsupportedOperationException()

    override fun initDevice(toughness: Int) = false

    override fun initDevice(toughness: Int, retries: Int) = false
}
