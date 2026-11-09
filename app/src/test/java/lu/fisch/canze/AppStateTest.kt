package lu.fisch.canze

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.settings.AppConstants

class AppStateTest :
    ShouldSpec({
        should("start with the values from before the settings are loaded") {
            val state = AppState()

            state.car shouldBe CarInfo.CAR_NONE.toInt()
            state.milesMode shouldBe false
            state.altFieldsMode shouldBe false
            state.safeDrivingMode shouldBe true
            state.bluetoothBackgroundMode shouldBe false
            state.debugLogMode shouldBe false
            state.fieldLogMode shouldBe false
            state.toastLevel shouldBe AppConstants.TOAST_NONE.toInt()
            state.deviceType.shouldBeNull()
        }

        should("be created and kept by the AppContainer") {
            val container = AppContainer({ error("no settings in this test") })

            container.appState.car = CarInfo.CAR_TWIZY.toInt()
            container.appState.car shouldBe CarInfo.CAR_TWIZY.toInt()
            AppState().car shouldBe CarInfo.CAR_NONE.toInt()
        }

        should("read and write the holder of the application container") {
            val state = CanZeApplication.container.appState
            val savedCar = state.car
            val savedMiles = state.milesMode
            val savedAlt = state.altFieldsMode
            val savedSafe = state.safeDrivingMode
            val savedBackground = state.bluetoothBackgroundMode
            val savedDebug = state.debugLogMode
            val savedFieldLog = state.fieldLogMode
            val savedToast = state.toastLevel
            val savedType = state.deviceType
            try {
                state.car = CarInfo.CAR_ZOE_R240.toInt()
                state.car shouldBe CarInfo.CAR_ZOE_R240.toInt()

                state.milesMode = true
                state.milesMode shouldBe true

                state.altFieldsMode = true
                state.altFieldsMode shouldBe true

                state.safeDrivingMode = false
                state.safeDrivingMode shouldBe false

                state.bluetoothBackgroundMode = true
                state.bluetoothBackgroundMode shouldBe true

                state.debugLogMode = true
                state.debugLogMode shouldBe true

                state.fieldLogMode = true
                state.fieldLogMode shouldBe true

                state.toastLevel = AppConstants.TOAST_ELM.toInt()
                state.toastLevel shouldBe AppConstants.TOAST_ELM.toInt()

                state.deviceType = "USB"
                state.deviceType shouldBe "USB"
            } finally {
                state.car = savedCar
                state.milesMode = savedMiles
                state.altFieldsMode = savedAlt
                state.safeDrivingMode = savedSafe
                state.bluetoothBackgroundMode = savedBackground
                state.debugLogMode = savedDebug
                state.fieldLogMode = savedFieldLog
                state.toastLevel = savedToast
                state.deviceType = savedType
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
