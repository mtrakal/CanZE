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
/*
 * Helper class to manage the Bluetooth connection
 */
package lu.fisch.canze.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.os.Build
import android.os.ParcelFileDescriptor
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.InvalidParameterException
import java.util.UUID
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.interfaces.BluetoothEvent

/**
 * Created by robertfisch on 03.09.2015.
 */
class BluetoothManager private constructor() {
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null

    private val bluetoothAdapter: BluetoothAdapter?
    private var bluetoothSocket: BluetoothSocket? = null

    var isDummyMode: Boolean = false

    private var bluetoothEvent: BluetoothEvent? = null

    private var retryThread: Thread? = null
    private val retryLock = "" // ugly! but retryThread itself can be null

    private var connectBluetoothAddress: String? = null
    private var connectSecure = false
    private var connectRetries = 0
    private var retry = true

    // same text as before ("BluetoothManager: ..."), now with a level
    private fun logD(text: String?) = AppLog.d(LOG_PREFIX + text)

    private fun logI(text: String?) = AppLog.i(LOG_PREFIX + text)

    private fun logW(text: String?) = AppLog.w(LOG_PREFIX + text)

    val hardwareState: Int
        /**
         * Determine the state of the Bluetooth hardware
         *
         * @return the state of the Bluetooth hardware
         */
        get() {
            // Check for Bluetooth support and then check to make sure it is turned on
            // Emulator doesn't support Bluetooth and will return null

            if (this.isDummyMode) return STATE_BLUETOOTH_ACTIVE

            if (bluetoothAdapter == null) {
                return STATE_BLUETOOTH_NOT_AVAILABLE
            } else {
                if (bluetoothAdapter.isEnabled) {
                    return STATE_BLUETOOTH_ACTIVE
                } else {
                    return STATE_BLUETOOTH_NOT_ACTIVE
                }
            }
        }

    // the socket type that worked last time is tried first
    private var lastWorkingSocketType = -1

    /**
     * Create a new manager
     */
    init {
        // get Bluetooth adapter
        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter()
    }

    /**
     * Creates a new Bluetooth socket from a given device
     */
    @Throws(IOException::class)
    private fun createBluetoothSocket(device: BluetoothDevice, socketType: Int): BluetoothSocket? {
        when (socketType) {
            SOCKET_INSECURE -> return device.createInsecureRfcommSocketToServiceRecord(MY_UUID)

            SOCKET_CHANNEL_1 -> {
                try {
                    val m = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                    return m.invoke(device, 1) as BluetoothSocket?
                } catch (e: Exception) {
                    throw IOException("createRfcommSocket(1) not available: " + e.message)
                }
                return device.createRfcommSocketToServiceRecord(MY_UUID)
            }

            else -> return device.createRfcommSocketToServiceRecord(MY_UUID)
        }
    }

    private fun socketTypeOrder(secure: Boolean): IntArray {
        val order = if (secure) {
            intArrayOf(SOCKET_SECURE, SOCKET_INSECURE, SOCKET_CHANNEL_1)
        } else {
            intArrayOf(SOCKET_INSECURE, SOCKET_SECURE, SOCKET_CHANNEL_1)
        }
        if (lastWorkingSocketType >= 0) {
            // move the last working type to the front
            val reordered = IntArray(order.size)
            reordered[0] = lastWorkingSocketType
            var i = 1
            for (type in order) if (type != lastWorkingSocketType) reordered[i++] = type
            return reordered
        }
        return order
    }

    fun connect() {
        if (this.isDummyMode) return

        if (connectBluetoothAddress == null) throw InvalidParameterException("connect() has to be called at least once with parameters!")
        connect(connectBluetoothAddress, connectSecure, connectRetries)
    }

    fun connect(bluetoothAddress: String?, secure: Boolean, retries: Int) {
        if (this.isDummyMode) return

        retry = true
        privateConnect(bluetoothAddress, secure, retries)
    }

    private fun privateConnect(bluetoothAddress: String?, secure: Boolean, retries: Int) {
        synchronized(retryLock) {
            if (retryThread?.isAlive == true) {
                logI("BT: aborting connect (another one is in progress ...)")
                return
            }
        }

        if (retry) {
            // remember parameters
            connectBluetoothAddress = bluetoothAddress
            connectSecure = secure
            connectRetries = retries

            // only continue if we got an address
            if (bluetoothAddress != null && !bluetoothAddress.isEmpty() && this.hardwareState == STATE_BLUETOOTH_ACTIVE) {
                // make sure there is no more active connection

                if (bluetoothSocket?.isConnected == true) {
                    try {
                        logI("Closing previous socket")
                        // bluetoothSocket.close();
                        closeSocketAndclearFileDescriptor()
                        bluetoothSocket = null
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }

                // execute attached event
                bluetoothEvent?.onBeforeConnect()

                // set up a pointer to the remote node using it's address.
                logD("Get remote device: " + bluetoothAddress)
                val adapter = bluetoothAdapter
                if (adapter == null) {
                    logW("BluetoothManager.connect: no Bluetooth adapter")
                    return
                }
                val device = adapter.getRemoteDevice(bluetoothAddress)

                try {
                    // discovery is resource intensive and makes connects fail, so make sure it is stopped
                    logD("Cancel discovery")
                    bluetoothAdapter.cancelDiscovery()

                    // try the different socket types until one connects
                    for (socketType in socketTypeOrder(secure)) {
                        try {
                            logI("Create new socket (" + SOCKET_TYPE_NAMES[socketType] + ")")
                            bluetoothSocket = createBluetoothSocket(device, socketType)
                            logI("Connect the socket")
                            bluetoothSocket?.connect()
                            lastWorkingSocketType = socketType
                            logI("Socket connected (" + SOCKET_TYPE_NAMES[socketType] + ")")
                            break
                        } catch (e: IOException) {
                            logW("Socket connect failed (" + SOCKET_TYPE_NAMES[socketType] + "): " + e.message)
                            closeSocketAndclearFileDescriptor()
                            bluetoothSocket = null
                        }
                    }
                    if (bluetoothSocket == null) throw IOException("no socket type could connect")

                    logI("Connect the streams")
                    // init with null
                    inputStream = null
                    outputStream = null
                    // connect input
                    bluetoothSocket?.let { inputStream = it.inputStream }

                    // connect output
                    bluetoothSocket?.let { outputStream = it.outputStream }

                    // execute attached event
                    bluetoothEvent?.onAfterConnect(bluetoothSocket)

                    // stop here and return if everything went well
                    if (inputStream != null && outputStream != null) {
                        logI("Connected")
                        return
                    }
                } catch (e: IOException) {
                    logW("Connect failed: " + e.message)
                } catch (e: SecurityException) {
                    // BLUETOOTH_CONNECT not granted (Android 12+)
                    logW("Connect failed, missing Bluetooth permission: " + e.message)
                }
            }
            // if we reach this line, something went wrong and no connection has been established
            logW("Something went wrong")
            if (bluetoothAddress == null || bluetoothAddress.isEmpty()) {
                logW("No device address given")
            } else if (this.hardwareState == STATE_BLUETOOTH_NOT_ACTIVE) {
                logW("Bluetooth not active")
            }

            if (bluetoothSocket != null) {
                // try {
                logI("Closing socket again ...")
            }
            // bluetoothSocket.close();
            closeSocketAndclearFileDescriptor()

            // } catch (IOException e) {
            //     e.printStackTrace();
            // }
            logD(retries.toString() + " tries left")
            if (retries != RETRIES_NONE) {
                // avoid thread state mismatches
                synchronized(retryLock) {
                    if (retryThread?.isAlive != true) {
                        if (retryThread != null) {
                            retryThread?.interrupt()
                        }
                        logI("Starting new try")
                        retryThread = Thread(object : Runnable {
                            override fun run() {
                                try {
                                    Thread.sleep((2 * 1000).toLong())
                                } catch (e: Exception) {
                                    // ignore
                                }
                                (
                                    Thread(object : Runnable {
                                        override fun run() {
                                            instance.privateConnect(bluetoothAddress, secure, retries - 1)
                                        }
                                    })
                                    ).start()
                            }
                        })
                        // if STILL something goes wrong, in spite of the synchronize, throw hands in the air and do nothing
                        try {
                            retryThread?.start()
                        } catch (e: Exception) {
                            // do nothing
                        }
                    } else {
                        logD("Another try is still running --> abort this one")
                        logD("Alive: " + retryThread?.isAlive)
                    }
                }
            }
        }
    }

    fun disconnect() {
        if (this.isDummyMode) return

        try {
            // execute attached event
            bluetoothEvent?.onBeforeDisconnect(bluetoothSocket)

            retry = false

            if (retryThread?.isAlive == true) {
                logD("Waiting for retry-thread to stop ...")
                retryThread?.join()
            }

            logI("Closing socket")
            // close the socket
            if (bluetoothSocket != null) {
                // bluetoothSocket.close();
                closeSocketAndclearFileDescriptor()
            }

            // execute attached event
            bluetoothEvent?.onAfterDisconnect()

            logI("Closed")
            // } catch (IOException e) {
            //     e.printStackTrace();
        } catch (e: InterruptedException) {
            e.printStackTrace()
        }
    }

    /* --------------------------------
     * input / output
     \ ------------------------------ */
    // write a message to the output stream
    fun write(message: String) {
        if (this.isDummyMode) return

        if (bluetoothSocket?.isConnected == true) {
            val msgBuffer: ByteArray = message.toByteArray()
            try {
                // outputstream should never be nll here, but seen it in crash reports so
                // the strategy is to simply avoid
                if (outputStream != null) {
                    outputStream?.write(msgBuffer)
                } else {
                    AppLog.d("BluetoothManager.write: outputStream is null")
                }
            } catch (e: IOException) {
                AppLog.d("BT: Error sending > " + e.message)
            }
        } else {
            AppLog.d("Write failed! Socket is closed ... M = " + message)
        }
    }

    @Throws(IOException::class)
    fun read(buffer: ByteArray?): Int {
        if (this.isDummyMode || bluetoothSocket == null) return 0

        val stream = inputStream
        if (bluetoothSocket?.isConnected == true && stream != null) {
            return stream.read(buffer)
        } else {
            return 0
        }
    }

    @Throws(IOException::class)
    fun read(): Int {
        if (this.isDummyMode || bluetoothSocket == null) return -1

        val stream = inputStream
        if (bluetoothSocket?.isConnected == true && stream != null) {
            return stream.read()
        } else {
            return -1
        }
    }

    @Throws(IOException::class)
    fun available(): Int {
        if (this.isDummyMode || bluetoothSocket == null) return 0

        val stream = inputStream
        if (bluetoothSocket?.isConnected == true && stream != null) {
            return stream.available()
        } else {
            return 0
        }
    }

    val isConnected: Boolean
        get() {
            return this.isDummyMode || bluetoothSocket?.isConnected == true
        }

    /* --------------------------------
     * Events
     \ ------------------------------ */
    fun setBluetoothEvent(bluetoothEvent: BluetoothEvent?) {
        if (this.isDummyMode) return

        this.bluetoothEvent = bluetoothEvent
    }

    /*
     * https://codeday.me/jp/qa/20190630/1142774.html (use google translate)
     * https://stackoverflow.com/questions/21166222/connecting-to-bluetooth-device-fails-in-deep-sleep
     * lint balks ar getDeclaredField. Ignore that
     *
     */
    @Synchronized
    private fun closeSocketAndclearFileDescriptor() {
        if (bluetoothSocket == null) return
        try {
            if (Build.VERSION.SDK_INT < 23) {
                val field = BluetoothSocket::class.java.getDeclaredField("mPfd")
                field.isAccessible = true
                val mPfd = field.get(bluetoothSocket) as ParcelFileDescriptor?
                if (null != mPfd) {
                    mPfd.close()
                }
            }
            bluetoothSocket?.close()
        } catch (e: Exception) {
            /* do nothing */
        }
    }

    companion object {
        private const val LOG_PREFIX = "BluetoothManager: "

        /* --------------------------------
         * Sigleton stuff
     \ ------------------------------ */
        private var holder: BluetoothManager? = null

        @JvmStatic
        val instance: BluetoothManager
            get() = holder ?: BluetoothManager().also { holder = it }

        /* --------------------------------
         * Attributes
     \ ------------------------------ */
        // SPP UUID service
        private val MY_UUID: UUID? = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        @JvmField
        val STATE_BLUETOOTH_NOT_AVAILABLE: Int = -1
        const val STATE_BLUETOOTH_ACTIVE: Int = 1
        const val STATE_BLUETOOTH_NOT_ACTIVE: Int = 0

        const val RETRIES_NONE: Int = 0

        @JvmField
        val RETRIES_INFINITE: Int = -1

        // Ways to open an RFCOMM socket. Cheap ELM327 clones often have a broken SDP record or no
        // authentication at all, so if the "proper" secure SPP socket fails we fall back to an
        // insecure one, and finally to a raw RFCOMM channel 1 socket (what most OBD apps do).
        private const val SOCKET_SECURE = 0
        private const val SOCKET_INSECURE = 1
        private const val SOCKET_CHANNEL_1 = 2
        private val SOCKET_TYPE_NAMES = arrayOf<String?>("secure SPP", "insecure SPP", "RFCOMM channel 1")
    }
}
