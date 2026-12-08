package lu.fisch.canze.data.settings

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.hoho.android.usbserial.driver.UsbSerialProber
import java.util.Locale
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import lu.fisch.canze.devices.transport.UsbTransport
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.settings.BleDongle
import lu.fisch.canze.domain.settings.BleScanFailedException
import lu.fisch.canze.domain.settings.BluetoothState
import lu.fisch.canze.domain.settings.DongleFinder
import lu.fisch.canze.domain.settings.SettingChoice

/** [DongleFinder] on the phone's Bluetooth adapter and USB host (as `SettingsActivity` did it). */
@SuppressLint("MissingPermission") // ComposeMainActivity asks for the Bluetooth permissions before it opens the settings; scans check [canScan]
class AndroidDongleFinder(context: Context, private val logger: Logger) : DongleFinder {
    private val context = context.applicationContext

    @Suppress("DEPRECATION") // getDefaultAdapter works on all API levels the app supports
    private val adapter: BluetoothAdapter?
        get() = BluetoothAdapter.getDefaultAdapter()

    override fun bluetoothState(): BluetoothState {
        val adapter = adapter
        return when {
            adapter == null -> BluetoothState.MISSING
            !adapter.isEnabled -> BluetoothState.OFF
            else -> BluetoothState.ON
        }
    }

    override fun pairedDevices(): List<SettingChoice> {
        val devices = try {
            adapter?.bondedDevices.orEmpty()
        } catch (e: SecurityException) {
            logger.d("No permission to list the paired devices", e)
            emptySet()
        }
        return devices.map { device -> SettingChoice(alias(device) + "\n" + device.address, device.address) }
    }

    /**
     * The name the user gave the device in Android's Bluetooth settings (hidden `getAliasName`),
     * so several dongles can be told apart; the device name when that is not available.
     * See https://stackoverflow.com/questions/20658142/getting-the-renamed-name-of-an-android-bluetoothdevice
     */
    private fun alias(device: BluetoothDevice): String? {
        val name: String? = try {
            device.name
        } catch (e: SecurityException) {
            logger.d("No permission to read the device name", e)
            null
        }
        return try {
            device.javaClass.getMethod("getAliasName").invoke(device) as String?
        } catch (expected: ReflectiveOperationException) {
            name
        } catch (expected: SecurityException) {
            name
        }
    }

    @Suppress("TooGenericExceptionCaught") // a USB driver may fail in any way; the list still opens (as before)
    override fun usbDevices(): List<SettingChoice> = try {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager?
        if (usbManager == null) {
            emptyList()
        } else {
            UsbSerialProber.getDefaultProber().findAllDrivers(usbManager).flatMap { driver ->
                driver.ports.map { port ->
                    val device = driver.device
                    val label = String.format(Locale.ROOT, "USB: 0x%04x/0x%04x (Port %d)", device.vendorId, device.productId, port.portNumber)
                    SettingChoice(label + "\n" + driver.javaClass.simpleName, UsbTransport.ADDRESS_PREFIX + device.deviceId + ":" + port.portNumber)
                }
            }
        }
    } catch (e: Exception) {
        logger.d("Failed to enumerate USB devices: " + e.message)
        emptyList()
    }

    override fun canScan(): Boolean = scanPermissions().all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    override fun scanBle(): Flow<BleDongle>? {
        val scanner = adapter?.bluetoothLeScanner ?: return null
        return callbackFlow {
            val callback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    val name = result.scanRecord?.deviceName ?: deviceName(result.device)
                    // OBD dongles always advertise a name
                    if (name != null && name.isNotBlank()) trySend(BleDongle(name, result.device.address))
                }

                override fun onScanFailed(errorCode: Int) {
                    close(BleScanFailedException(errorCode))
                }
            }
            scanner.startScan(callback)
            awaitClose {
                try {
                    scanner.stopScan(callback)
                } catch (expected: SecurityException) {
                    // the permission was revoked meanwhile
                } catch (expected: IllegalStateException) {
                    // Bluetooth was switched off meanwhile
                }
            }
        }
    }

    private fun deviceName(device: BluetoothDevice): String? = try {
        device.name
    } catch (expected: SecurityException) {
        null
    }

    companion object {
        /** What a BLE scan needs: scan and connect from Android 12, the location before. */
        fun scanPermissions(): Array<String> = if (Build.VERSION.SDK_INT > Build.VERSION_CODES.R) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
}
