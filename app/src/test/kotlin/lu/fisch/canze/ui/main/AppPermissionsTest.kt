package lu.fisch.canze.ui.main

import android.Manifest
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

class AppPermissionsTest :
    ShouldSpec({
        val none = { _: String -> false }
        val all = { _: String -> true }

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

        should("decide on the result of the first permission asked for") {
            val both = listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
            AppPermissions.firstGranted(both, mapOf(both[0] to true, both[1] to false)) shouldBe true
            AppPermissions.firstGranted(both, mapOf(both[0] to false, both[1] to true)) shouldBe false
            AppPermissions.firstGranted(both, emptyMap()) shouldBe false
            AppPermissions.firstGranted(emptyList(), mapOf(both[0] to true)) shouldBe false
        }
    })
