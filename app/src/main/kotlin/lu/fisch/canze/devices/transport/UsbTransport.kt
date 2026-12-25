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

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import com.hoho.android.usbserial.util.SerialInputOutputManager
import java.io.IOException
import java.util.ArrayDeque
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.classes.trimControlChars
import lu.fisch.canze.domain.elmtest.LinkIdentity
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.AppMessages
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.UserMessage

/**
 * USB serial transport (FTDI, CH340, CP210x, PL2303, CDC-ACM through usb-serial-for-android).
 * Address format: "USB:deviceId:portNumber".
 *
 * ELM327 clones do not agree on a baud rate (38400 is the ELM default, but 9600, 57600,
 * 115200 and others are common), so the rate is detected by probing for the ELM prompt.
 */
class UsbTransport @JvmOverloads constructor(private val address: String?, private val logger: Logger = AppLog) : ElmTransport {
    private var usbPort: UsbSerialPort? = null
    private var connection: UsbDeviceConnection? = null
    private var ioManager: SerialInputOutputManager? = null

    @Volatile
    private var linkIdentity = LinkIdentity()
    private val rxQueue = ArrayDeque<Byte>()

    @Synchronized
    override fun connect(): Boolean {
        if (isConnected) return true
        try {
            if (address == null || !address.startsWith(ADDRESS_PREFIX)) {
                logger.d("USB: No USB device configured in settings")
                return false
            }
            // "USB:deviceId:port"; older versions stored the label here, which then falls back to
            // the only serial device present below
            var savedDeviceId = -1
            var savedPortNumber = 0
            val parts: Array<String?> = address.split(":".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
            try {
                savedDeviceId = parts[1]!!.trimControlChars().toInt()
                savedPortNumber = parts[2]!!.trimControlChars().toInt()
            } catch (e: RuntimeException) {
                logger.w("USB: Invalid USB device address format: " + address)
            }

            val context: Context? = CanZeApplication.container.appContext
            val usbManager = context?.getSystemService(Context.USB_SERVICE) as UsbManager?
            if (usbManager == null) {
                logger.w("USB: UsbManager not available")
                return false
            }

            var selectedPort: UsbSerialPort? = null
            val drivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager)
            for (driver in drivers) {
                if (driver.device.deviceId != savedDeviceId) continue
                for (port in driver.ports) {
                    if (port.portNumber == savedPortNumber) selectedPort = port
                }
            }
            // device ids change on every re-plug, so fall back to the only serial device present
            if (selectedPort == null && drivers.size == 1 && !drivers.get(0).ports.isEmpty()) {
                logger.d("USB: configured device id not found, using the only USB serial device present")
                selectedPort = drivers.get(0).ports.get(0)
            }
            if (selectedPort == null) {
                logger.d("USB: Configured USB device not found (deviceId=" + savedDeviceId + ", port=" + savedPortNumber + ")")
                return false
            }

            val usbDevice = selectedPort.driver.device
            if (!usbManager.hasPermission(usbDevice)) {
                // Do not wait for the answer here: the permission dialog pauses the activity, which
                // disconnects the device (and would block on this lock). The answer arrives as a
                // broadcast, which connects again (see permissionReceiver).
                val now = System.currentTimeMillis()
                if (now - lastPermissionRequest > PERMISSION_REQUEST_INTERVAL) {
                    lastPermissionRequest = now
                    logger.i("USB: No permission for device, requesting permission")
                    registerPermissionReceiver(context)
                    // mutable, so the system can add EXTRA_PERMISSION_GRANTED
                    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                    val permissionIntent = PendingIntent.getBroadcast(
                        context,
                        0,
                        Intent(ACTION_USB_PERMISSION).setPackage(context.packageName),
                        flags,
                    )
                    usbManager.requestPermission(usbDevice, permissionIntent)
                } else {
                    // the dialog is still open, or was answered moments ago: do not open another one
                    logger.i("USB: No permission yet, waiting for the permission dialog")
                }
                return false
            }

            connection = usbManager.openDevice(usbDevice)
            if (connection == null) {
                logger.w("USB: Failed to open device connection")
                return false
            }
            usbPort = selectedPort
            linkIdentity = identityOf(usbDevice)
            usbPort?.open(connection)
            usbPort?.setParameters(lastWorkingBaudRate, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
            // several CH340 / FTDI based cables only pass data when DTR/RTS are asserted
            try {
                usbPort?.dtr = true
                usbPort?.rts = true
            } catch (e: IOException) {
                logger.w("USB: DTR/RTS not supported: " + e.message)
            } catch (e: UnsupportedOperationException) {
                logger.w("USB: DTR/RTS not supported: " + e.message)
            }

            ioManager = SerialInputOutputManager(
                usbPort,
                object : SerialInputOutputManager.Listener {
                    override fun onNewData(data: ByteArray) {
                        synchronized(rxQueue) {
                            for (b in data) rxQueue.add(b)
                        }
                    }

                    override fun onRunError(e: Exception) {
                        logger.w("USB: IO error: " + e.message)
                        disconnect()
                    }
                },
            )
            ioManager?.start()

            detectBaudRate()
            logger.i("USB: Connected (deviceId=" + savedDeviceId + ", port=" + savedPortNumber + ", baud=" + lastWorkingBaudRate + ")")
            return true
        } catch (e: Exception) {
            logger.w("USB: Connection error: " + e.message)
            disconnect()
            return false
        }
    }

    /**
     * Send ATI and wait for the ELM prompt. Try the last working rate first. (A bare CR is not
     * enough: it repeats the last command, and clones stay silent on it right after a reset.)
     */
    @Throws(IOException::class, InterruptedException::class)
    private fun detectBaudRate() {
        if (probe(lastWorkingBaudRate)) return
        for (baud in BAUD_RATES) {
            if (baud != lastWorkingBaudRate && probe(baud)) return
        }
        logger.d("USB: no ELM prompt at any baud rate, keeping " + lastWorkingBaudRate)
        usbPort?.setParameters(lastWorkingBaudRate, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
    }

    @Throws(IOException::class, InterruptedException::class)
    private fun probe(baud: Int): Boolean {
        usbPort?.setParameters(baud, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
        Thread.sleep(50)
        clear()
        write("ati\r")
        var waited = 0
        while (waited < 500) {
            Thread.sleep(20)
            synchronized(rxQueue) {
                for (b in rxQueue) {
                    if (b == '>'.code.toByte()) {
                        logger.d("USB: ELM prompt found at " + baud + " baud")
                        lastWorkingBaudRate = baud
                        rxQueue.clear()
                        return true
                    }
                }
            }
            waited += 20
        }
        return false
    }

    private fun clear() {
        synchronized(rxQueue) {
            rxQueue.clear()
        }
    }

    @Synchronized
    override fun disconnect() {
        if (ioManager != null) {
            ioManager?.setListener(null)
            ioManager?.stop()
            ioManager = null
        }
        try {
            if (usbPort?.isOpen == true) usbPort?.close()
        } catch (e: IOException) {
            logger.w("USB: Disconnect error: " + e.message)
        }
        usbPort = null
        if (connection != null) {
            connection?.close()
            connection = null
        }
        clear()
    }

    override val isConnected: Boolean
        get() = usbPort != null && connection != null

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
        val port = usbPort
        if (port == null) return
        try {
            port.write(message.toByteArray(), WRITE_TIMEOUT)
        } catch (e: IOException) {
            logger.w("USB: Write error: " + e.message)
        }
    }

    override val name: String
        get() = "USB"

    /** The converter (vendor and product id, its strings), never its serial number. */
    override val identity: LinkIdentity
        get() = linkIdentity

    private fun identityOf(device: UsbDevice): LinkIdentity {
        val strings = try {
            device.manufacturerName to device.productName
        } catch (e: SecurityException) {
            logger.d("USB: no device strings: " + e.message)
            null to null
        }
        return LinkIdentity(manufacturer = strings.first, model = strings.second, usbVendorId = device.vendorId, usbProductId = device.productId)
    }

    companion object {
        const val ADDRESS_PREFIX: String = "USB:"
        private const val ACTION_USB_PERMISSION = "lu.fisch.canze.USB_PERMISSION"
        private val BAUD_RATES = intArrayOf(38400, 115200, 9600, 57600, 230400, 500000)
        private const val WRITE_TIMEOUT = 1000

        private var lastWorkingBaudRate: Int = BAUD_RATES[0]
        private const val PERMISSION_REQUEST_INTERVAL: Long = 30000
        private var lastPermissionRequest: Long = 0

        private var permissionReceiverRegistered = false

        /**
         * Connects the current device once the user granted the USB permission. Waiting for the
         * activity to resume is not enough: it can resume (other system dialogs) before the answer.
         */
        @Synchronized
        private fun registerPermissionReceiver(context: Context) {
            if (permissionReceiverRegistered) return
            permissionReceiverRegistered = true
            ContextCompat.registerReceiver(
                context.applicationContext,
                object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent) {
                        val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                        AppLog.i("USB: permission " + (if (granted) "granted" else "denied")) // static receiver: no instance logger
                        if (!granted) {
                            AppMessages.show(UserMessage.Text("USB permission denied. CanZE can't use the dongle.", MessageLevel.ALWAYS))
                            return
                        }
                        val device = CanZeApplication.container.device
                        if (device != null && !device.usesBluetoothManager() && !device.isConnected) {
                            Thread(Runnable { device.connect() }).start()
                        }
                    }
                },
                IntentFilter(ACTION_USB_PERMISSION),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
    }
}
