package lu.fisch.canze.ui.main

import android.Manifest
import android.content.pm.PackageManager
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

class AppPermissionsTest :
    ShouldSpec({
        val none = { _: String -> false }
        val all = { _: String -> true }
        val granted = PackageManager.PERMISSION_GRANTED
        val denied = PackageManager.PERMISSION_DENIED

        should("ask for BLUETOOTH_CONNECT and BLUETOOTH_SCAN together on Android 12+") {
            AppPermissions.bluetoothToRequest(31, none)
                .shouldContainExactly(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
            AppPermissions.bluetoothToRequest(36) { it == Manifest.permission.BLUETOOTH_CONNECT }.size shouldBe 2
        }

        should("ask for nothing when both Bluetooth permissions are granted or before Android 12") {
            AppPermissions.bluetoothToRequest(33, all).shouldBeEmpty()
            AppPermissions.bluetoothToRequest(30, none).shouldBeEmpty()
        }

        should("ask for ACCESS_LOCAL_NETWORK only on Android 17+ with the WiFi dongle") {
            AppPermissions.localNetworkToRequest(37, true, none).shouldContainExactly(Manifest.permission.ACCESS_LOCAL_NETWORK)
            AppPermissions.localNetworkToRequest(37, true, all).shouldBeEmpty()
            AppPermissions.localNetworkToRequest(37, false, none).shouldBeEmpty()
            AppPermissions.localNetworkToRequest(36, true, none).shouldBeEmpty()
        }

        should("need no storage permission from Android 11") {
            AppPermissions.storageCheck(30, none) shouldBe AppPermissions.StorageCheck.NOT_NEEDED
            AppPermissions.storageCheck(34, none) shouldBe AppPermissions.StorageCheck.NOT_NEEDED
        }

        should("request the storage permission before Android 11 unless it is granted") {
            AppPermissions.storageCheck(29, none) shouldBe AppPermissions.StorageCheck.MUST_REQUEST
            AppPermissions.storageCheck(24, all) shouldBe AppPermissions.StorageCheck.GRANTED
        }

        should("use BLUETOOTH_CONNECT on Android 12+ and BLUETOOTH before to allow Bluetooth") {
            AppPermissions.hasBluetoothAccess(31) { it == Manifest.permission.BLUETOOTH_CONNECT } shouldBe true
            AppPermissions.hasBluetoothAccess(31) { it == Manifest.permission.BLUETOOTH } shouldBe false
            AppPermissions.hasBluetoothAccess(30) { it == Manifest.permission.BLUETOOTH } shouldBe true
            AppPermissions.hasBluetoothAccess(30) { it == Manifest.permission.BLUETOOTH_CONNECT } shouldBe false
        }

        should("decide on the first result of a request") {
            AppPermissions.onResult(100, intArrayOf(granted, denied)) shouldBe AppPermissions.ResultAction.CONFIGURE_BLUETOOTH
            AppPermissions.onResult(100, intArrayOf(denied, granted)) shouldBe AppPermissions.ResultAction.NONE
            AppPermissions.onResult(101, intArrayOf(granted)) shouldBe AppPermissions.ResultAction.CONFIGURE_BLUETOOTH
            AppPermissions.onResult(102, intArrayOf(granted)) shouldBe AppPermissions.ResultAction.STORAGE_GRANTED
            AppPermissions.onResult(102, intArrayOf()) shouldBe AppPermissions.ResultAction.STORAGE_DENIED
            AppPermissions.onResult(7, intArrayOf(granted)) shouldBe AppPermissions.ResultAction.NONE
        }
    })
