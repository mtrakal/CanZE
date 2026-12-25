package lu.fisch.canze.data.connection

import lu.fisch.canze.R
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Message
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.logging.RecordingLogger
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.RecordingUserMessages
import lu.fisch.canze.domain.messages.UserMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionManagerTest {

    /** Device without a dongle that records what the manager does with it. */
    private class FakeDevice(private val direct: Boolean, private val connects: Boolean = true) : Device() {
        val calls = mutableListOf<String>()

        override fun usesBluetoothManager() = !direct

        override val isConnected: Boolean
            get() = false

        override fun connect(): Boolean {
            calls += "connect"
            return connects
        }

        override fun disconnect() {
            calls += "disconnect"
        }

        override fun stopAndJoin() {
            calls += "stopAndJoin"
        }

        override fun clearFields() {
            calls += "clearFields"
        }

        override fun requestFreeFrame(frame: Frame): Message = throw UnsupportedOperationException()

        override fun requestIsoTpFrame(frame: Frame): Message = throw UnsupportedOperationException()

        override fun initDevice(toughness: Int) = false

        override fun initDevice(toughness: Int, retries: Int) = false
    }

    private class RecordingLink : BluetoothLink {
        val calls = mutableListOf<String>()

        override fun connect(address: String?, secure: Boolean) {
            calls += "connect $address secure=$secure"
        }

        override fun reconnect() {
            calls += "reconnect"
        }

        override fun disconnect() {
            calls += "disconnect"
        }
    }

    private val link = RecordingLink()
    private val messages = RecordingUserMessages()
    private val background = mutableListOf<Runnable>()

    private fun manager(device: Device?) =
        ConnectionManager({ device }, link, messages, RecordingLogger()) { background += it }

    @Test
    fun connect_classicBluetooth_goesThroughTheLinkWithTheTarget() {
        val manager = manager(FakeDevice(direct = false))
        manager.setBluetoothTarget("AA:BB:CC:DD:EE:FF", secure = false)

        manager.connect()

        assertEquals(listOf("connect AA:BB:CC:DD:EE:FF secure=false"), link.calls)
    }

    @Test
    fun deviceReplaced_classicByADirectOne_closesTheClassicLink() {
        val classic = FakeDevice(direct = false)
        val ble = FakeDevice(direct = true)

        link.deviceReplaced(classic, ble)

        assertEquals(listOf("disconnect"), link.calls)
    }

    @Test
    fun deviceReplaced_classicByClassicOrDirectByAnything_leavesTheLink() {
        link.deviceReplaced(FakeDevice(direct = false), FakeDevice(direct = false))
        link.deviceReplaced(FakeDevice(direct = true), FakeDevice(direct = false))
        link.deviceReplaced(FakeDevice(direct = true), null)

        assertTrue(link.calls.isEmpty())
    }

    @Test
    fun deviceReplaced_classicByNone_closesTheClassicLink() {
        link.deviceReplaced(FakeDevice(direct = false), null)

        assertEquals(listOf("disconnect"), link.calls)
    }

    @Test
    fun connect_withoutADevice_stillStartsTheBluetoothManager() {
        manager(null).connect()

        assertEquals(listOf("connect null secure=true"), link.calls)
    }

    @Test
    fun connect_directDevice_connectsInTheBackgroundAndNotViaBluetooth() {
        val device = FakeDevice(direct = true)
        val manager = manager(device)

        manager.connect()
        assertTrue(device.calls.isEmpty())
        background.single().run()

        assertEquals(listOf("connect"), device.calls)
        assertTrue(link.calls.isEmpty())
        assertTrue(messages.messages.isEmpty())
    }

    @Test
    fun connect_directDeviceFails_tellsTheUser() {
        val manager = manager(FakeDevice(direct = true, connects = false))

        manager.connect()
        background.single().run()

        assertEquals(
            listOf(UserMessage.Resource(R.string.message_CantConnect, MessageLevel.ALWAYS)),
            messages.messages,
        )
    }

    @Test
    fun connect_failingAgain_tellsTheUserOnceUntilConnectedOrStopped() {
        val manager = manager(FakeDevice(direct = true, connects = false))
        val failure = UserMessage.Resource(R.string.message_CantConnect, MessageLevel.ALWAYS)
        fun attempt() {
            manager.connect()
            background.removeAt(0).run()
        }

        // the poller restarts the connection over and over
        repeat(5) { attempt() }
        assertEquals(listOf(failure), messages.messages)

        manager.connectionEvents {}.onAfterConnect(null)
        attempt()
        manager.disconnect(reset = true)
        attempt()
        assertEquals(listOf(failure, failure, failure), messages.messages)
    }

    @Test
    fun disconnect_classicBluetooth_stopsThePollerThenTheLink() {
        val device = FakeDevice(direct = false)

        manager(device).disconnect(reset = false)

        assertEquals(listOf("stopAndJoin"), device.calls)
        assertEquals(listOf("disconnect"), link.calls)
    }

    @Test
    fun disconnect_withReset_clearsTheFields() {
        val device = FakeDevice(direct = false)

        manager(device).disconnect(reset = true)

        assertEquals(listOf("stopAndJoin", "clearFields"), device.calls)
    }

    @Test
    fun disconnect_directDevice_disconnectsTheDeviceNotTheLink() {
        val device = FakeDevice(direct = true)

        manager(device).disconnect(reset = false)

        assertEquals(listOf("stopAndJoin", "disconnect"), device.calls)
        assertTrue(link.calls.isEmpty())
    }

    @Test
    fun restart_disconnectsKeepingTheFieldsThenConnects() {
        val device = FakeDevice(direct = false)
        val manager = manager(device)

        manager.restart()

        assertEquals(listOf("stopAndJoin"), device.calls)
        assertEquals(listOf("disconnect", "connect null secure=true"), link.calls)
    }

    @Test
    fun stateFollowsTheConnectionEvents() {
        val manager = manager(null)
        var connectedCalls = 0
        val events = manager.connectionEvents { connectedCalls++ }
        assertEquals(ConnectionState.DISCONNECTED, manager.state.value)

        events.onBeforeConnect()
        assertEquals(ConnectionState.CONNECTING, manager.state.value)

        events.onAfterConnect(null)
        assertEquals(ConnectionState.CONNECTED, manager.state.value)
        assertEquals(1, connectedCalls)

        events.onAfterDisconnect()
        assertEquals(ConnectionState.DISCONNECTED, manager.state.value)

        events.onAfterConnect(null)
        manager.reportDisconnected()
        assertEquals(ConnectionState.DISCONNECTED, manager.state.value)
    }

    @Test
    fun ensureConnected_reconnectsADisconnectedDongle() {
        manager(FakeDevice(direct = false)).ensureConnected()
        background.single().run()
        assertEquals(listOf("reconnect"), link.calls)

        background.clear()
        val direct = FakeDevice(direct = true, connects = false)
        manager(direct).ensureConnected()
        background.single().run()
        assertEquals(listOf("connect"), direct.calls)
        assertEquals(listOf(UserMessage.Resource(R.string.message_CantConnect, MessageLevel.ALWAYS)), messages.messages)
    }

    @Test
    fun ensureConnected_withoutDevice_doesNothing() {
        manager(null).ensureConnected()
        assertTrue(background.isEmpty())
    }
}
