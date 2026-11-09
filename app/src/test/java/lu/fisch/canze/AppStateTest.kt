package lu.fisch.canze

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import lu.fisch.canze.activities.MainActivity

class AppStateTest :
    ShouldSpec({
        should("start with the values from before the settings are loaded") {
            val state = AppState()

            state.car shouldBe MainActivity.CAR_NONE.toInt()
            state.milesMode shouldBe false
            state.altFieldsMode shouldBe false
            state.safeDrivingMode shouldBe true
            state.bluetoothBackgroundMode shouldBe false
            state.debugLogMode shouldBe false
            state.fieldLogMode shouldBe false
            state.toastLevel shouldBe MainActivity.TOAST_NONE.toInt()
            state.deviceType.shouldBeNull()
        }

        should("be created and kept by the AppContainer") {
            val container = AppContainer({ error("no settings in this test") })

            container.appState.car = MainActivity.CAR_TWIZY.toInt()
            container.appState.car shouldBe MainActivity.CAR_TWIZY.toInt()
            AppState().car shouldBe MainActivity.CAR_NONE.toInt()
        }

        should("make the MainActivity companion read and write the holder of the application container") {
            val state = CanZeApplication.container.appState
            val savedCar = MainActivity.car
            val savedMiles = MainActivity.milesMode
            val savedAlt = MainActivity.altFieldsMode
            val savedSafe = MainActivity.safeDrivingMode
            val savedBackground = MainActivity.bluetoothBackgroundMode
            val savedDebug = MainActivity.debugLogMode
            val savedFieldLog = MainActivity.fieldLogMode
            val savedToast = MainActivity.toastLevel
            val savedType = MainActivity.deviceType
            try {
                MainActivity.car = MainActivity.CAR_ZOE_R240.toInt()
                state.car shouldBe MainActivity.CAR_ZOE_R240.toInt()

                state.milesMode = true
                MainActivity.milesMode shouldBe true

                MainActivity.altFieldsMode = true
                state.altFieldsMode shouldBe true

                MainActivity.safeDrivingMode = false
                state.safeDrivingMode shouldBe false

                MainActivity.bluetoothBackgroundMode = true
                state.bluetoothBackgroundMode shouldBe true

                MainActivity.debugLogMode = true
                state.debugLogMode shouldBe true

                MainActivity.fieldLogMode = true
                state.fieldLogMode shouldBe true

                MainActivity.toastLevel = MainActivity.TOAST_ELM.toInt()
                state.toastLevel shouldBe MainActivity.TOAST_ELM.toInt()

                MainActivity.deviceType = "USB"
                state.deviceType shouldBe "USB"
            } finally {
                MainActivity.car = savedCar
                MainActivity.milesMode = savedMiles
                MainActivity.altFieldsMode = savedAlt
                MainActivity.safeDrivingMode = savedSafe
                MainActivity.bluetoothBackgroundMode = savedBackground
                MainActivity.debugLogMode = savedDebug
                MainActivity.fieldLogMode = savedFieldLog
                MainActivity.toastLevel = savedToast
                MainActivity.deviceType = savedType
            }
        }

        should("give the gateway URL for an HTTP gateway and the Bluetooth address otherwise") {
            val state = AppState()
            state.dongleAddress().shouldBeNull()

            state.bluetoothDeviceAddress = "00:11:22:33:44:55"
            state.bluetoothDeviceName = "OBDII"
            state.gatewayUrl = "http://192.168.0.10:8080"
            state.dongleAddress() shouldBe "00:11:22:33:44:55"

            state.bluetoothDeviceName = "HTTP Gateway"
            state.dongleAddress() shouldBe "http://192.168.0.10:8080"
        }

        should("start not driving") {
            AppState().isDriving shouldBe false
        }
    })
