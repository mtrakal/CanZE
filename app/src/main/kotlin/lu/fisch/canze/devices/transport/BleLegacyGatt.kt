// Android 7 to 12 (API 24 to 32, the app supports them) have only these GATT calls; newer versions use the
// replacements in BleTransport. Every deprecated GATT call lives in this file, nowhere else.
@file:Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")

package lu.fisch.canze.devices.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.content.Context
import android.os.Build

/** The GATT calls of the older Android versions (before 13, before 17 for the connect). */
@SuppressLint("MissingPermission") // BleTransport connects only with the Bluetooth permission
internal object BleLegacyGatt {
    /** Before Android 17: no [android.bluetooth.BluetoothGattConnectionSettings]. */
    fun connect(device: BluetoothDevice, context: Context, callback: BluetoothGattCallback): BluetoothGatt? =
        device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)

    /** Before Android 13: the value goes into the descriptor first. */
    fun writeDescriptor(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, value: ByteArray): Boolean {
        descriptor.value = value
        return gatt.writeDescriptor(descriptor)
    }

    /** Before Android 13: the value and the write type go into the characteristic first. */
    fun writeCharacteristic(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray, writeType: Int): Boolean {
        characteristic.writeType = writeType
        characteristic.value = value
        return gatt.writeCharacteristic(characteristic)
    }
}

/**
 * A GATT callback that hears notifications on every Android version: 13+ calls the callback with the
 * value (and the old one too), older versions only the old one.
 */
internal abstract class NotifyingGattCallback : BluetoothGattCallback() {
    /** A notification (or indication) with its value. */
    abstract fun onNotification(value: ByteArray?)

    /** The answer to a read of [characteristic]: its [value] when [status] is success. */
    abstract fun onRead(characteristic: BluetoothGattCharacteristic, value: ByteArray?, status: Int)

    override fun onCharacteristicRead(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray, status: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) onRead(characteristic, value, status)
    }

    override fun onCharacteristicRead(g: BluetoothGatt?, characteristic: BluetoothGattCharacteristic, status: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) onRead(characteristic, characteristic.value, status)
    }

    override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) onNotification(value)
    }

    override fun onCharacteristicChanged(g: BluetoothGatt?, characteristic: BluetoothGattCharacteristic) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) onNotification(characteristic.value)
    }
}
