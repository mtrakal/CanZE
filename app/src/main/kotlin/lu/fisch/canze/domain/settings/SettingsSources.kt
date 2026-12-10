package lu.fisch.canze.domain.settings

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import lu.fisch.canze.domain.home.HomeTab

/** One entry of a settings list: the text it shows and the value behind it. */
@Immutable
data class SettingChoice(val label: String, val value: String)

enum class BluetoothState {
    /** The phone has no Bluetooth adapter. */
    MISSING,
    OFF,
    ON,
}

/** A BLE device found by a scan: its advertised name and its MAC address. */
data class BleDongle(val name: String, val address: String)

/** The scan could not start (`ScanCallback.onScanFailed`). */
class BleScanFailedException(val errorCode: Int) : Exception("BLE scan failed ($errorCode)")

/** The dongles the device list of the settings offers, from the phone's Bluetooth and USB. */
interface DongleFinder {
    fun bluetoothState(): BluetoothState

    /** Paired Bluetooth devices: "alias\naddress" and the address. */
    fun pairedDevices(): List<SettingChoice>

    /** USB serial ports: "USB: 0xvvvv/0xpppp (Port n)\ndriver" and "USB:deviceId:port". */
    fun usbDevices(): List<SettingChoice>

    /** The permissions a BLE scan needs are granted. */
    fun canScan(): Boolean

    /**
     * Scans for BLE devices while collected; every advertisement of a named device is emitted
     * (duplicates included). Fails with [BleScanFailedException]. Null when the phone has no
     * BLE scanner (Bluetooth switched off meanwhile).
     */
    fun scanBle(): Flow<BleDongle>?
}

/** The choices of "Startup activity": the menu tabs and their screens (values: "tab:" + the `HomeTab` key, or the `ScreenCatalog` key). */
interface StartupScreens {
    /** Each tab ("tab:main", "-- Main --") followed by its screens (key, title). */
    fun choices(): List<SettingChoice>

    /** The tab that lists the screen [screenKey]; null when none does. */
    fun menuOf(screenKey: String): HomeTab?

    companion object {
        /** Values of the tab entries: this prefix and the `HomeTab` key. */
        const val TAB_PREFIX = "tab:"

        /** The choice value of [tab]. */
        fun valueOf(tab: HomeTab): String = TAB_PREFIX + tab.key

        /** The tab a choice value stands for; null for a screen key or an unknown tab. */
        fun tabOf(value: String): HomeTab? = if (value.startsWith(TAB_PREFIX)) HomeTab.fromKey(value.removePrefix(TAB_PREFIX)) else null
    }
}
