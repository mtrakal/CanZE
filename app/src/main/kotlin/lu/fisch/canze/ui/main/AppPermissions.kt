package lu.fisch.canze.ui.main

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

/**
 * Which runtime permissions CanZE asks for, per Android version (the logic of the former
 * `checkPermissions` and `onRequestPermissionsResult` of the old main activity), free of the Android framework
 * so that it can be tested.
 */
object AppPermissions {
    private const val FIRST_BLUETOOTH_RUNTIME_SDK = 31
    private const val LOCAL_NETWORK_RUNTIME_SDK = 37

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

    /**
     * Whether the first permission asked for was granted (the old callback looked at `grantResults[0]` only);
     * false for a request the system cancelled (no results).
     */
    fun firstGranted(asked: List<String>, results: Map<String, Boolean>): Boolean = asked.firstOrNull()?.let { results[it] } == true
}

/**
 * Asks for the permissions of [AppPermissions] on an activity (Activity Result API) and remembers the
 * storage state. Create it while the activity is created (the launchers are registered then).
 */
class PermissionController(private val activity: ComponentActivity, private val usesWifi: () -> Boolean, onBluetoothGranted: () -> Unit) {
    /** Whether the CanZE folder may be written (Android 11+: always). */
    var storageGranted = false
        private set

    private var askedBluetooth: List<String> = emptyList()
    private val bluetoothRequest = activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (AppPermissions.firstGranted(askedBluetooth, it)) onBluetoothGranted()
    }

    // the WiFi dongle just connects (or not) on the next try
    private val localNetworkRequest = activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    private val storageRequest = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { storageGranted = it }

    private fun isGranted(permission: String) =
        ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED

    fun hasBluetoothAccess(): Boolean = AppPermissions.hasBluetoothAccess(Build.VERSION.SDK_INT, ::isGranted)

    /** May be called from any thread. */
    fun check() {
        val sdk = Build.VERSION.SDK_INT
        val bluetooth = AppPermissions.bluetoothToRequest(sdk, ::isGranted)
        if (bluetooth.isNotEmpty()) {
            askedBluetooth = bluetooth
            onMain { bluetoothRequest.launch(bluetooth.toTypedArray()) }
        }
        val localNetwork = AppPermissions.localNetworkToRequest(sdk, usesWifi(), ::isGranted)
        if (localNetwork.isNotEmpty()) onMain { localNetworkRequest.launch(localNetwork.toTypedArray()) }
        when (AppPermissions.storageCheck(sdk, ::isGranted)) {
            AppPermissions.StorageCheck.NOT_NEEDED -> storageGranted = true

            // granted earlier: there is no permission result callback then
            AppPermissions.StorageCheck.GRANTED -> storageGranted = true

            AppPermissions.StorageCheck.MUST_REQUEST -> {
                storageGranted = false
                onMain { storageRequest.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) }
            }
        }
    }

    // a launcher is started on the main thread; check() also runs on the connection lane
    private fun onMain(block: () -> Unit) = activity.runOnUiThread(block)
}
