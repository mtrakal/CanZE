package lu.fisch.canze.data.device

import kotlinx.coroutines.test.TestScope
import lu.fisch.canze.bluetooth.AndroidBluetoothManager
import lu.fisch.canze.data.device.DeviceFactory.Kind
import lu.fisch.canze.devices.CanSee
import lu.fisch.canze.devices.ELM327
import lu.fisch.canze.devices.Http
import lu.fisch.canze.domain.logging.RecordingLogger
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.RecordingUserMessages
import lu.fisch.canze.domain.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceFactoryTest {
    private val factory = DeviceFactory(AndroidBluetoothManager(null, TestScope()), RecordingLogger(), RecordingUserMessages())

    private fun settings(type: String, address: String? = null) = AppSettings(
        deviceName = null,
        deviceAddress = address,
        httpGatewayUrl = null,
        deviceType = type,
        safeDrivingMode = true,
        backgroundMode = false,
        milesMode = false,
        altFieldsMode = false,
        debugLog = false,
        fieldLog = false,
        toastLevel = MessageLevel.DONGLE,
        car = 0,
    )

    @Test
    fun aDongleIsChosenWithAKnownTypeAndAnAddress() {
        assertTrue(factory.isConfigured(settings("ELM327", "AA:BB:CC:DD:EE:FF")))
        assertTrue(factory.isConfigured(settings("ELM327Ble", "BLE:AA:BB:CC:DD:EE:FF")))
        assertTrue(factory.isConfigured(settings("Http")))
        // opening the settings stores the type of the first entry, without an address
        assertFalse(factory.isConfigured(settings("ELM327", "")))
        assertFalse(factory.isConfigured(settings("ELM327", null)))
        assertFalse(factory.isConfigured(settings("")))
    }

    @Test
    fun theDeviceTypeSelectsTheDevice() {
        assertEquals(Kind.CAN_SEE, factory.kindOf(settings("CanSee")))
        assertEquals(Kind.CAN_SEE, factory.kindOf(settings("Bob Due")))
        assertEquals(Kind.HTTP, factory.kindOf(settings("Http")))
        assertEquals(Kind.HTTP, factory.kindOf(settings("ELM327Http")))
        assertEquals(Kind.NONE, factory.kindOf(settings("Arduino")))
        assertEquals(Kind.NONE, factory.kindOf(settings("")))
    }

    @Test
    fun forAnElm327TheAddressPrefixSelectsTheTransport() {
        for (type in listOf("ELM327", "ELM327Wifi", "ELM327Ble", "USB")) {
            assertEquals(type, Kind.ELM327_BLE, factory.kindOf(settings(type, "BLE:AA:BB:CC:DD:EE:FF")))
            assertEquals(type, Kind.ELM327_USB, factory.kindOf(settings(type, "USB:1234:5678")))
            assertEquals(type, Kind.ELM327_WIFI, factory.kindOf(settings(type, "WIFI:192.168.0.10:35000")))
        }
    }

    @Test
    fun withoutAPrefix_anElm327UsesClassicBluetoothUnlessItIsTheWifiType() {
        assertEquals(Kind.ELM327_BLUETOOTH, factory.kindOf(settings("ELM327", "AA:BB:CC:DD:EE:FF")))
        assertEquals(Kind.ELM327_BLUETOOTH, factory.kindOf(settings("ELM327Ble", null)))
        assertEquals(Kind.ELM327_BLUETOOTH, factory.kindOf(settings("USB", null)))
        assertEquals(Kind.ELM327_WIFI, factory.kindOf(settings("ELM327Wifi", "192.168.0.10:35000")))
    }

    @Test
    fun createBuildsTheSelectedDevice() {
        assertTrue(factory.create(settings("CanSee")) is CanSee)
        assertTrue(factory.create(settings("Http")) is Http)
        assertTrue(factory.create(settings("ELM327", "AA:BB:CC:DD:EE:FF")) is ELM327)
        assertTrue(factory.create(settings("ELM327", "BLE:AA:BB:CC:DD:EE:FF")) is ELM327)
        assertTrue(factory.create(settings("USB", "USB:1234:5678")) is ELM327)
        assertTrue(factory.create(settings("ELM327Wifi", "192.168.0.10:35000")) is ELM327)
        assertNull(factory.create(settings("Arduino")))
    }
}
