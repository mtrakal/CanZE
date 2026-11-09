package lu.fisch.canze.ui.main

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * Which runtime permissions CanZE asks for, per Android version (the logic of the former
 * `checkPermissions` and `onRequestPermissionsResult` of the old main activity), free of the Android framework
 * so that it can be tested.
 */
object AppPermissions {
    const val REQUEST_BLUETOOTH = 100
    const val REQUEST_STORAGE = 102
    const val REQUEST_LOCAL_NETWORK = 103

    private const val FIRST_BLUETOOTH_RUNTIME_SDK = 31
    private const val LOCAL_NETWORK_RUNTIME_SDK = 37

    /** What the permission result asks for. */
    enum class ResultAction { CONFIGURE_BLUETOOTH, STORAGE_GRANTED, STORAGE_DENIED, NONE }

    /** The state of the storage permission before anything is asked. */
    enum class StorageCheck { NOT_NEEDED, GRANTED, MUST_REQUEST }

    /**
     * Android 12+: BLUETOOTH_CONNECT and BLUETOOTH_SCAN, both at once (a second request while the
     * first dialog is showing is dropped by Android), empty if both are granted or on older versions.
     */
    @SuppressLint("InlinedApi") // only used when [sdk] >= 31
    fun bluetoothToRequest(sdk: Int, isGranted: (String) -> Boolean): List<String> {
        if (sdk < FIRST_BLUETOOTH_RUNTIME_SDK) return emptyList()
        val both = listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        return if (both.all(isGranted)) emptyList() else both
    }

    /**
     * Android 17+ (targetSdk 37): talking to a device on the local network (the WiFi dongle) needs
     * ACCESS_LOCAL_NETWORK, a runtime permission of the NEARBY_DEVICES group. Only asked when the
     * WiFi dongle is the configured device.
     */
    @SuppressLint("InlinedApi") // only used when [sdk] >= 37
    fun localNetworkToRequest(sdk: Int, usesWifi: Boolean, isGranted: (String) -> Boolean): List<String> {
        if (sdk < LOCAL_NETWORK_RUNTIME_SDK || !usesWifi) return emptyList()
        val permission = Manifest.permission.ACCESS_LOCAL_NETWORK
        return if (isGranted(permission)) emptyList() else listOf(permission)
    }

    /** Android 11+: files go to Download/CanZE, which needs no permission. */
    fun storageCheck(sdk: Int, isGranted: (String) -> Boolean): StorageCheck = when {
        sdk >= Build.VERSION_CODES.R -> StorageCheck.NOT_NEEDED
        isGranted(Manifest.permission.WRITE_EXTERNAL_STORAGE) -> StorageCheck.GRANTED
        else -> StorageCheck.MUST_REQUEST
    }

    /** Whether Bluetooth may be used: BLUETOOTH_CONNECT on Android 12+, BLUETOOTH before. */
    @SuppressLint("InlinedApi") // only used when [sdk] >= 31
    fun hasBluetoothAccess(sdk: Int, isGranted: (String) -> Boolean): Boolean =
        if (sdk >= FIRST_BLUETOOTH_RUNTIME_SDK) {
            isGranted(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            isGranted(Manifest.permission.BLUETOOTH)
        }

    /** The first result decides, as the old callback looked at `grantResults[0]` only. */
    fun onResult(requestCode: Int, grantResults: IntArray): ResultAction {
        val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
        return when (requestCode) {
            REQUEST_BLUETOOTH, REQUEST_BLUETOOTH_SCAN -> if (granted) ResultAction.CONFIGURE_BLUETOOTH else ResultAction.NONE
            REQUEST_STORAGE -> if (granted) ResultAction.STORAGE_GRANTED else ResultAction.STORAGE_DENIED
            else -> ResultAction.NONE
        }
    }

    // 101 was a request of its own for BLUETOOTH_SCAN once; the result is still handled
    private const val REQUEST_BLUETOOTH_SCAN = 101
}

/** Asks for the permissions of [AppPermissions] on an activity and remembers the storage state. */
class PermissionController(private val activity: Activity, private val usesWifi: () -> Boolean, private val onBluetoothGranted: () -> Unit) {
    /** Whether the CanZE folder may be written (Android 11+: always). */
    var storageGranted = false
        private set

    private fun isGranted(permission: String) =
        ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED

    fun hasBluetoothAccess(): Boolean = AppPermissions.hasBluetoothAccess(Build.VERSION.SDK_INT, ::isGranted)

    /** May be called from any thread. */
    fun check() {
        val sdk = Build.VERSION.SDK_INT
        val bluetooth = AppPermissions.bluetoothToRequest(sdk, ::isGranted)
        if (bluetooth.isNotEmpty()) {
            ActivityCompat.requestPermissions(activity, bluetooth.toTypedArray(), AppPermissions.REQUEST_BLUETOOTH)
        }
        val localNetwork = AppPermissions.localNetworkToRequest(sdk, usesWifi(), ::isGranted)
        if (localNetwork.isNotEmpty()) {
            ActivityCompat.requestPermissions(activity, localNetwork.toTypedArray(), AppPermissions.REQUEST_LOCAL_NETWORK)
        }
        when (AppPermissions.storageCheck(sdk, ::isGranted)) {
            AppPermissions.StorageCheck.NOT_NEEDED -> storageGranted = true

            // granted earlier: there is no permission result callback then
            AppPermissions.StorageCheck.GRANTED -> storageGranted = true

            AppPermissions.StorageCheck.MUST_REQUEST -> {
                storageGranted = false
                ActivityCompat.requestPermissions(
                    activity,
                    arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                    AppPermissions.REQUEST_STORAGE,
                )
            }
        }
    }

    fun onResult(requestCode: Int, grantResults: IntArray) {
        when (AppPermissions.onResult(requestCode, grantResults)) {
            AppPermissions.ResultAction.CONFIGURE_BLUETOOTH -> onBluetoothGranted()
            AppPermissions.ResultAction.STORAGE_GRANTED -> storageGranted = true
            AppPermissions.ResultAction.STORAGE_DENIED -> storageGranted = false
            AppPermissions.ResultAction.NONE -> Unit
        }
    }
}
