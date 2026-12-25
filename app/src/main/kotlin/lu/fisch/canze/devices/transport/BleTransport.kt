/*
    CanZE
    Take a closer look at your ZE car

    Copyright (C) 2015 - The CanZE Team
    http://canze.fisch.lu

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or any
    later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/
package lu.fisch.canze.devices.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattConnectionSettings
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.os.Build
import java.util.ArrayDeque
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import kotlin.concurrent.Volatile
import lu.fisch.canze.classes.trimControlChars
import lu.fisch.canze.devices.transport.BleUart.Characteristic
import lu.fisch.canze.domain.elmtest.LinkIdentity
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger

/**
 * Bluetooth Low Energy transport for BLE ELM327 dongles (Vgate iCar Pro BLE, Veepeak BLE,
 * vLinker, most "BLE 4.0" clones). These are not paired, they are found by a scan and
 * addressed as "BLE:AA:BB:CC:DD:EE:FF".
 *
 * GATT is asynchronous, the ELM327 driver is not: every step of the connect sequence and every
 * written packet waits for its callback.
 */
@SuppressLint("MissingPermission") // BLUETOOTH_CONNECT is requested by ComposeMainActivity, SecurityException is caught
class BleTransport(address: String?, private val context: Context?, private val bluetooth: BluetoothManager?, private val logger: Logger = AppLog) :
    ElmTransport {
    private val macAddress: String

    @Volatile
    private var gatt: BluetoothGatt? = null

    @Volatile
    private var writeCharacteristic: BluetoothGattCharacteristic? = null

    @Volatile
    private var writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT

    @Volatile
    private var packetSize = 20

    @Volatile
    private var connected = false

    @Volatile
    private var linkIdentity = LinkIdentity()

    /** The value of the last characteristic read (Device Information). */
    @Volatile
    private var lastRead: String? = null

    private val rxQueue = ArrayDeque<Byte?>()
    private val writeDone = Semaphore(0)

    @Volatile
    private var step: CountDownLatch? = null

    @Volatile
    private var stepSuccess = false

    @Volatile
    private var cancelled = false

    private val connectLock = Any()
    private val writeLock = Any()
    private val gattLock = Any()

    private val callback = object : NotifyingGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt?, status: Int, newState: Int) {
            logger.i("BLE: connection state " + newState + ", status " + status)
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                finishStep(true)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                connected = false
                writeDone.release()
                finishStep(false)
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt?, status: Int) {
            finishStep(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onDescriptorWrite(g: BluetoothGatt?, descriptor: BluetoothGattDescriptor?, status: Int) {
            finishStep(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onMtuChanged(g: BluetoothGatt?, mtu: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) packetSize = mtu - 3
            logger.d("BLE: MTU " + mtu + ", status " + status + ", packet size " + packetSize)
            finishStep(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onPhyUpdate(g: BluetoothGatt?, txPhy: Int, rxPhy: Int, status: Int) {
            logger.d("BLE: PHY tx " + txPhy + ", rx " + rxPhy + ", status " + status)
        }

        override fun onCharacteristicWrite(g: BluetoothGatt?, characteristic: BluetoothGattCharacteristic?, status: Int) {
            writeDone.release()
        }

        override fun onNotification(value: ByteArray?) = received(value)

        override fun onRead(characteristic: BluetoothGattCharacteristic, value: ByteArray?, status: Int) {
            lastRead = if (status == BluetoothGatt.GATT_SUCCESS) value?.toString(Charsets.UTF_8)?.trim { it <= ' ' }?.takeIf { it.isNotEmpty() } else null
            finishStep(status == BluetoothGatt.GATT_SUCCESS)
        }
    }

    init {
        var mac = if (address == null) "" else address.trimControlChars()
        if (mac.uppercase(Locale.getDefault()).startsWith(ADDRESS_PREFIX)) mac = mac.substring(ADDRESS_PREFIX.length)
        macAddress = mac.uppercase(Locale.getDefault())
    }

    private fun received(value: ByteArray?) {
        if (value == null) return
        synchronized(rxQueue) {
            for (b in value) rxQueue.add(b)
        }
    }

    private fun startStep() {
        stepSuccess = false
        step = CountDownLatch(1)
    }

    private fun finishStep(success: Boolean) {
        val latch = step
        stepSuccess = success
        if (latch != null) latch.countDown()
    }

    @Throws(InterruptedException::class)
    private fun awaitStep(timeout: Int): Boolean {
        val latch = step ?: return false
        return latch.await(timeout.toLong(), TimeUnit.MILLISECONDS) && stepSuccess && !cancelled
    }

    // connect waits up to CONNECT_TIMEOUT for the dongle. It has its own lock, so disconnect()
    // (called from onPause on the UI thread) never waits for it: that caused ANRs when the
    // dongle was out of range. disconnect() cancels a pending connect instead.
    override fun connect(): Boolean {
        synchronized(connectLock) { return connectLocked() }
    }

    private fun connectLocked(): Boolean {
        if (isConnected) return true
        cancelled = false
        val context = context
        val adapter = bluetooth?.adapter
        if (context == null || adapter == null || !adapter.isEnabled) {
            logger.w("BLE: Bluetooth not available or not enabled")
            return false
        }
        try {
            val device = adapter.getRemoteDevice(macAddress)
            adapter.cancelDiscovery()

            logger.i("BLE: connecting to " + macAddress)
            startStep()
            // work on a local reference: a parallel disconnect() may clear the field
            val g = connectGatt(device, context) ?: return fail("connect failed")
            gatt = g
            if (!awaitStep(CONNECT_TIMEOUT)) return fail(if (cancelled) "connect cancelled" else "connect failed")

            // some stacks drop the discovery when it is started right after connecting
            Thread.sleep(300)
            startStep()
            if (cancelled || !g.discoverServices() || !awaitStep(STEP_TIMEOUT)) return fail("service discovery failed")

            val found: MutableList<Characteristic> = ArrayList()
            for (service in g.services) {
                for (c in service.characteristics) {
                    found.add(Characteristic(service.uuid, c.uuid, c.properties))
                    logger.d("BLE: service " + service.uuid + " characteristic " + c.uuid + " properties " + c.properties)
                }
            }
            linkIdentity = LinkIdentity.ofMac(macAddress).copy(services = g.services.map { LinkIdentity.shortUuid(it.uuid.toString()) }.distinct())
            val channel = BleUart.pickChannel(found) ?: return fail("no serial service found, is this an OBD dongle?")
            logger.d("BLE: notify " + channel.notify.uuid + ", write " + channel.write.uuid)

            val notifyCharacteristic = g.getService(channel.notify.service)?.getCharacteristic(channel.notify.uuid)
                ?: return fail("notify characteristic disappeared")
            writeCharacteristic = g.getService(channel.write.service)?.getCharacteristic(channel.write.uuid)
                ?: return fail("write characteristic disappeared")
            writeType = if ((channel.write.properties and BleUart.PROPERTY_WRITE_NO_RESPONSE) != 0) {
                BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            } else {
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            }

            if (!enableNotifications(g, notifyCharacteristic)) return fail("enabling notifications failed")

            // a bigger MTU is nice to have, not a must
            startStep()
            if (g.requestMtu(DESIRED_MTU)) awaitStep(STEP_TIMEOUT)
            if (cancelled) return fail("connect cancelled")
            speedUp(g)
            readDeviceInformation(g)
            if (cancelled) return fail("connect cancelled")

            clear()
            connected = true
            logger.i("BLE: connected")
            return true
        } catch (e: SecurityException) {
            return fail("missing Bluetooth permission: " + e.message)
        } catch (e: IllegalArgumentException) {
            return fail("invalid address " + macAddress)
        } catch (e: InterruptedException) {
            return fail("interrupted")
        }
    }

    /** Android 17+ takes the connection settings, older versions the legacy call; callbacks on the binder thread as before. */
    private fun connectGatt(device: BluetoothDevice, context: Context): BluetoothGatt? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
            val settings = BluetoothGattConnectionSettings.Builder()
                .setTransport(BluetoothDevice.TRANSPORT_LE)
                // the MTU is requested after the discovery
                .setAutomaticMtuEnabled(false)
                .build()
            device.connectGatt(settings, { it.run() }, callback)
        } else {
            BleLegacyGatt.connect(device, context, callback)
        }

    /**
     * Throughput is capped by the connection interval: the default (balanced, 30-50 ms) gave about 15.6 kB/s and
     * 33 ms per request on a Vgate iCar Pro. High priority asks for 7.5-15 ms, 2M PHY doubles the air rate where
     * both sides support it. Both are requests: the dongle may refuse, the connection works either way.
     */
    private fun speedUp(g: BluetoothGatt) {
        val priority = g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
        logger.d("BLE: high connection priority requested: " + priority)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            g.setPreferredPhy(BluetoothDevice.PHY_LE_2M_MASK, BluetoothDevice.PHY_LE_2M_MASK, BluetoothDevice.PHY_OPTION_NO_PREFERRED)
        }
    }

    /** The Device Information service (maker, model, versions), if the dongle has it: for the dongle statistics. */
    @Throws(InterruptedException::class)
    private fun readDeviceInformation(g: BluetoothGatt) {
        val service = g.getService(DEVICE_INFORMATION) ?: return
        fun read(uuid: UUID): String? {
            val characteristic = service.getCharacteristic(uuid) ?: return null
            lastRead = null
            startStep()
            return if (!cancelled && g.readCharacteristic(characteristic) && awaitStep(READ_TIMEOUT)) lastRead else null
        }
        linkIdentity = linkIdentity.copy(
            manufacturer = read(MANUFACTURER_NAME),
            model = read(MODEL_NUMBER),
            firmware = read(FIRMWARE_REVISION),
            hardware = read(HARDWARE_REVISION),
            software = read(SOFTWARE_REVISION),
        )
        logger.d("BLE: device information " + linkIdentity)
    }

    @Throws(InterruptedException::class)
    private fun enableNotifications(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic): Boolean {
        if (!g.setCharacteristicNotification(characteristic, true)) return false
        val descriptor = characteristic.getDescriptor(BleUart.CLIENT_CHARACTERISTIC_CONFIG)
            ?: return true // nothing to configure, notifications may just work

        val value = if ((characteristic.properties and BleUart.PROPERTY_NOTIFY) != 0) {
            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        } else {
            BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        }
        startStep()
        val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            g.writeDescriptor(descriptor, value) == BluetoothStatusCodes.SUCCESS
        } else {
            BleLegacyGatt.writeDescriptor(g, descriptor, value)
        }
        return started && awaitStep(STEP_TIMEOUT)
    }

    private fun fail(reason: String?): Boolean {
        logger.d("BLE: " + reason)
        closeGatt()
        return false
    }

    private fun clear() {
        synchronized(rxQueue) {
            rxQueue.clear()
        }
    }

    // never blocks: wakes up a pending connect or write and closes the GATT connection
    override fun disconnect() {
        cancelled = true
        finishStep(false)
        closeGatt()
    }

    private fun closeGatt() {
        connected = false
        val g: BluetoothGatt?
        synchronized(gattLock) {
            g = gatt
            gatt = null
            writeCharacteristic = null
        }
        if (g != null) {
            try {
                g.disconnect()
                g.close()
            } catch (e: SecurityException) {
                logger.w("BLE: disconnect failed: " + e.message)
            }
        }
        writeDone.release()
        clear()
    }

    override val isConnected: Boolean
        get() = connected && gatt != null

    override fun available(): Int {
        synchronized(rxQueue) {
            return rxQueue.size
        }
    }

    override fun read(): Int {
        synchronized(rxQueue) {
            val b = rxQueue.poll()
            return if (b == null) -1 else (b.toInt() and 0xff)
        }
    }

    override fun write(message: String) {
        synchronized(writeLock) { writeLocked(message) }
    }

    private fun writeLocked(message: String) {
        val g = gatt
        val characteristic = writeCharacteristic
        if (!connected || g == null || characteristic == null) return
        try {
            for (packet in BleUart.chunk(message.toByteArray(), packetSize)) {
                writeDone.drainPermits()
                var started = false
                // the GATT queue refuses a write while it is busy (e.g. a notification is
                // being delivered), so retry a few times before giving up
                var attempt = 0
                while (attempt < WRITE_ATTEMPTS && !started) {
                    if (attempt > 0) Thread.sleep(WRITE_RETRY_DELAY.toLong())
                    started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        g.writeCharacteristic(characteristic, packet, writeType) == BluetoothStatusCodes.SUCCESS
                    } else {
                        BleLegacyGatt.writeCharacteristic(g, characteristic, packet, writeType)
                    }
                    attempt++
                }
                if (!started) {
                    logger.d("BLE: write not started")
                    return
                }
                // one write at a time, GATT drops writes issued while another one is pending
                if (!writeDone.tryAcquire(WRITE_TIMEOUT.toLong(), TimeUnit.MILLISECONDS)) {
                    logger.d("BLE: write timeout")
                    return
                }
            }
        } catch (e: SecurityException) {
            logger.w("BLE: write failed: " + e.message)
        } catch (e: InterruptedException) {
            logger.w("BLE: write failed: " + e.message)
        }
    }

    override val name: String
        get() = "BLE $macAddress"

    /** The OUI, the services and the Device Information of the dongle, known once connected. */
    override val identity: LinkIdentity
        get() = linkIdentity

    override fun extraLatency(): Int {
        // connection interval + notification delivery: multi frame answers came ~750 ms late
        return 1000
    }

    companion object {
        const val ADDRESS_PREFIX: String = "BLE:"
        private const val CONNECT_TIMEOUT = 10000
        private const val STEP_TIMEOUT = 5000
        private const val WRITE_TIMEOUT = 1000
        private const val WRITE_ATTEMPTS = 5
        private const val WRITE_RETRY_DELAY = 20

        // the default ATT MTU of 23 leaves 20 bytes per packet. Ask for more, accept what we get;
        // 247 fills one link layer packet with data length extension (251 bytes)
        private const val DESIRED_MTU = 247

        /** A read of the Device Information service: short, it delays the connect. */
        private const val READ_TIMEOUT = 1000
        private val DEVICE_INFORMATION: UUID = UUID.fromString("0000180a-0000-1000-8000-00805f9b34fb")
        private val MANUFACTURER_NAME: UUID = UUID.fromString("00002a29-0000-1000-8000-00805f9b34fb")
        private val MODEL_NUMBER: UUID = UUID.fromString("00002a24-0000-1000-8000-00805f9b34fb")
        private val FIRMWARE_REVISION: UUID = UUID.fromString("00002a26-0000-1000-8000-00805f9b34fb")
        private val HARDWARE_REVISION: UUID = UUID.fromString("00002a27-0000-1000-8000-00805f9b34fb")
        private val SOFTWARE_REVISION: UUID = UUID.fromString("00002a28-0000-1000-8000-00805f9b34fb")
    }
}
