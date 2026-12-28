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
package lu.fisch.canze.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager as SystemBluetoothManager
import android.bluetooth.BluetoothSocket
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.settings.BluetoothState
import lu.fisch.canze.interfaces.BluetoothEvent

/**
 * [BluetoothManager] on the phone's Bluetooth ([system], null without Bluetooth). A failed connect is
 * tried again every [RETRY_DELAY_MS] in [scope] until it connects or [disconnect] is called. A socket
 * that does not connect within [connectTimeoutMs] is closed (Android may wait for minutes).
 */
@SuppressLint("MissingPermission") // BLUETOOTH_CONNECT is asked for by ComposeMainActivity, a SecurityException is caught
class AndroidBluetoothManager(
    private val system: SystemBluetoothManager?,
    private val scope: CoroutineScope,
    private val logger: Logger = AppLog,
    private val connectTimeoutMs: Long = CONNECT_TIMEOUT_MS,
) : BluetoothManager {
    @Volatile
    private var socket: BluetoothSocket? = null

    @Volatile
    private var input: InputStream? = null

    @Volatile
    private var output: OutputStream? = null

    @Volatile
    override var events: BluetoothEvent? = null

    /** The pending retry: waits, then connects again (blocking, in [scope]). */
    @Volatile
    private var retryJob: Job? = null
    private val retryLock = Any()

    /** True while the retry job connects (a connect from outside then waits for it); false while it only waits. */
    @Volatile
    private var retryConnecting = false

    /** False after [disconnect]: no more retries, a connect in progress gives up. */
    @Volatile
    private var retry = true

    @Volatile
    private var lastAddress: String? = null

    @Volatile
    private var lastSecure = false

    /** The socket type that worked last time is tried first. */
    @Volatile
    private var lastWorkingType: SocketType? = null

    private val adapter: BluetoothAdapter?
        get() = system?.adapter

    override val state: BluetoothState
        get() {
            val adapter = adapter
            return when {
                adapter == null -> BluetoothState.MISSING
                adapter.isEnabled -> BluetoothState.ON
                else -> BluetoothState.OFF
            }
        }

    override val isConnected: Boolean
        get() = socket?.isConnected == true

    override fun connect(address: String?, secure: Boolean) {
        retry = true
        connect(address, secure, fromRetry = false)
    }

    override fun reconnect() {
        val address = checkNotNull(lastAddress) { "connect() has not been called with an address yet" }
        connect(address, lastSecure)
    }

    /** Connects; [fromRetry] when the retry job itself connects (it is "in progress" then). */
    private fun connect(address: String?, secure: Boolean, fromRetry: Boolean) {
        val busy = !fromRetry && synchronized(retryLock) {
            when {
                retryJob?.isActive != true -> false

                retryConnecting -> true

                else -> {
                    // the retry only waits: this connect (maybe to another dongle) goes first, at once
                    retryJob?.cancel()
                    retryJob = null
                    false
                }
            }
        }
        when {
            busy -> logger.i(LOG_PREFIX + "aborting connect (another one is in progress ...)")

            // disconnected meanwhile
            !retry -> Unit

            else -> {
                lastAddress = address
                lastSecure = secure
                if (!tryConnect(address, secure)) {
                    closeSocket()
                    // no retry after a disconnect (it cancels the retry and closes the socket of a connect in progress),
                    // nor without an address (the first start, no dongle chosen yet): it would hold up the connect to the dongle
                    if (retry && !address.isNullOrEmpty()) scheduleRetry(address, secure, fromRetry)
                }
            }
        }
    }

    /** One connect, over every socket type; true when the streams are open. */
    private fun tryConnect(address: String?, secure: Boolean): Boolean {
        val adapter = adapter
        val mac = address?.takeIf { it.isNotEmpty() }
        val problem = when {
            mac == null -> "no device address given"
            adapter == null -> "no Bluetooth adapter"
            !adapter.isEnabled -> "Bluetooth not active"
            else -> null
        }
        if (problem != null || adapter == null || mac == null) {
            logger.w(LOG_PREFIX + "Connect failed: $problem")
            return false
        }
        closeSocket()
        events?.onBeforeConnect()
        return try {
            logger.d(LOG_PREFIX + "Get remote device: $mac")
            val device = adapter.getRemoteDevice(mac)
            // discovery is resource intensive and makes connects fail, so make sure it is stopped
            adapter.cancelDiscovery()
            val connected = openSocket(device, secure) ?: throw IOException("no socket type could connect")
            input = connected.inputStream
            output = connected.outputStream
            events?.onAfterConnect(connected)
            logger.i(LOG_PREFIX + "Connected")
            true
        } catch (e: IOException) {
            logger.w(LOG_PREFIX + "Connect failed: " + e.message)
            false
        } catch (e: SecurityException) {
            logger.w(LOG_PREFIX + "Connect failed, missing Bluetooth permission: " + e.message)
            false
        } catch (e: IllegalArgumentException) {
            logger.w(LOG_PREFIX + "Connect failed, invalid address $mac: " + e.message)
            false
        }
    }

    /** Tries the socket types until one connects; null if none does or [disconnect] was called meanwhile. */
    private fun openSocket(device: BluetoothDevice, secure: Boolean): BluetoothSocket? {
        for (type in SocketType.order(secure, lastWorkingType)) {
            if (!retry) break
            try {
                logger.i(LOG_PREFIX + "Create new socket (${type.label})")
                val candidate = type.create(device)
                // a disconnect() closes it, which ends a connect that hangs
                socket = candidate
                // Android may wait for minutes (12 for an out of range dongle): close it after connectTimeoutMs
                val watchdog = scope.launch {
                    delay(connectTimeoutMs)
                    if (socket === candidate) {
                        logger.w(LOG_PREFIX + "Socket connect (${type.label}) takes longer than $connectTimeoutMs ms, closing it")
                        closeSocket()
                    }
                }
                try {
                    candidate.connect()
                } finally {
                    watchdog.cancel()
                }
                lastWorkingType = type
                logger.i(LOG_PREFIX + "Socket connected (${type.label})")
                return candidate
            } catch (e: IOException) {
                logger.w(LOG_PREFIX + "Socket connect failed (${type.label}): " + e.message)
                closeSocket()
            }
        }
        return null
    }

    private fun scheduleRetry(address: String?, secure: Boolean, fromRetry: Boolean) = synchronized(retryLock) {
        // the retry job itself schedules the next one; anybody else only if none is pending
        if (fromRetry || retryJob?.isActive != true) {
            logger.i(LOG_PREFIX + "Starting new try")
            retryJob = scope.launch {
                delay(RETRY_DELAY_MS)
                // a connect from outside cancels a retry that only waits, not one that connects
                if (!synchronized(retryLock) { isActive.also { if (it) retryConnecting = true } }) return@launch
                try {
                    connect(address, secure, fromRetry = true)
                } finally {
                    retryConnecting = false
                }
            }
        } else {
            logger.d(LOG_PREFIX + "Another try is still running --> abort this one")
        }
    }

    override fun disconnect() {
        events?.onBeforeDisconnect(socket)
        retry = false
        // no waiting: a pending retry stops at once, a connect in progress fails when the socket closes
        retryJob?.cancel()
        logger.i(LOG_PREFIX + "Closing socket")
        closeSocket()
        events?.onAfterDisconnect()
        logger.i(LOG_PREFIX + "Closed")
    }

    override fun write(message: String) {
        val stream = output
        if (!isConnected || stream == null) {
            logger.d(LOG_PREFIX + "Write failed! Socket is closed ... M = $message")
            return
        }
        try {
            stream.write(message.toByteArray())
        } catch (e: IOException) {
            logger.d(LOG_PREFIX + "Error sending > " + e.message)
        }
    }

    @Throws(IOException::class)
    override fun read(): Int {
        val stream = input
        if (!isConnected || stream == null) return -1
        val byte = stream.read()
        // Android 17 (targetSdk 37): the end of an RFCOMM stream instead of the IOException callers always got
        if (byte < 0) throw IOException("Bluetooth socket closed")
        return byte
    }

    @Throws(IOException::class)
    override fun available(): Int {
        val stream = input
        return if (isConnected && stream != null) stream.available() else 0
    }

    @Synchronized
    private fun closeSocket() {
        val current = socket ?: return
        socket = null
        input = null
        output = null
        try {
            current.close()
        } catch (e: IOException) {
            logger.d(LOG_PREFIX + "Closing the socket failed: " + e.message)
        }
    }

    /**
     * Ways to open an RFCOMM socket. Cheap ELM327 clones often have a broken SDP record or no
     * authentication at all, so if the "proper" secure SPP socket fails an insecure one follows, and
     * finally a raw RFCOMM channel 1 socket (what most OBD apps do).
     */
    private enum class SocketType(val label: String) {
        SECURE("secure SPP") {
            override fun create(device: BluetoothDevice): BluetoothSocket = device.createRfcommSocketToServiceRecord(SPP_UUID)
        },
        INSECURE("insecure SPP") {
            override fun create(device: BluetoothDevice): BluetoothSocket = device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
        },
        CHANNEL_1("RFCOMM channel 1") {
            // hidden API, not in the SDK
            override fun create(device: BluetoothDevice): BluetoothSocket = try {
                val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                method.invoke(device, 1) as? BluetoothSocket ?: throw IOException("createRfcommSocket(1) returned no socket")
            } catch (e: ReflectiveOperationException) {
                throw IOException("createRfcommSocket(1) not available: " + e.message, e)
            }
        }, ;

        @Throws(IOException::class)
        abstract fun create(device: BluetoothDevice): BluetoothSocket

        companion object {
            /** The order to try: the [last] working type first, then the secure or insecure SPP socket as asked. */
            fun order(secure: Boolean, last: SocketType?): List<SocketType> {
                val order = if (secure) listOf(SECURE, INSECURE, CHANNEL_1) else listOf(INSECURE, SECURE, CHANNEL_1)
                return if (last == null) order else listOf(last) + (order - last)
            }
        }
    }

    private companion object {
        // same text as before ("BluetoothManager: ..."), now with a level
        const val LOG_PREFIX = "BluetoothManager: "

        /** The pause before connecting again after a failed connect. */
        const val RETRY_DELAY_MS = 2000L

        /** The longest wait for one socket to connect: a dongle in range answers within a few seconds. */
        const val CONNECT_TIMEOUT_MS = 15_000L

        /** The Serial Port Profile. */
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
