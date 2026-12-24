package lu.fisch.canze.bluetooth

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.bluetooth.BluetoothManager as SystemBluetoothManager

/** The phone's Bluetooth adapter; null without Bluetooth or without a context (JVM tests). */
fun bluetoothAdapterOf(context: Context?): BluetoothAdapter? = context?.getSystemService(SystemBluetoothManager::class.java)?.adapter
