package lu.fisch.canze.ui.main

import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.actors.Field
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.interfaces.ApplicationFieldsRegistrar
import lu.fisch.canze.interfaces.FieldListener

/** Listens to the vehicle speed: above 10 km/h the car is driving (safe driving mode). */
object DrivingSpeedListener : FieldListener {
    const val SPEED_SID = "5d7.0"
    private const val DRIVING_ABOVE = 10

    override fun onFieldUpdateEvent(field: Field) {
        if (field.sID == SPEED_SID) {
            val appState = CanZeApplication.container.appState
            // the made-up speed of the demo must not lock the menus
            appState.isDriving = !appState.demoMode && field.getValue() > DRIVING_ABOVE
        }
    }
}

/** Registers the application wide fields with the device (was `registerApplicationFields` of the old main activity). */
class AppFieldRegistrar : ApplicationFieldsRegistrar {
    override fun registerApplicationFields() {
        val container = CanZeApplication.container
        val fields = container.fields
        val device = container.device
        var field: Field? = fields.getBySID(SPEED_SID)
        if (container.appState.safeDrivingMode) {
            // speed
            if (field != null) {
                field.addListener(DrivingSpeedListener) // callback is onFieldUpdateEvent
                device?.addApplicationField(field, SPEED_INTERVAL_MS)
            }
        } else {
            if (field != null) {
                field.removeListener(DrivingSpeedListener)
                device?.removeApplicationField(field)
            }
        }

        // (de)activate the secure gateway
        if (CarInfo.POKE_SECURE_GATEWAY) {
            field = fields.getBySID(GATEWAY_SID)
            if (CarInfo.isPh2) {
                if (field != null) {
                    field.addListener(DrivingSpeedListener) // callback is onFieldUpdateEvent
                    device?.addApplicationField(field, GATEWAY_INTERVAL_MS)
                }
            } else {
                if (field != null) {
                    field.removeListener(DrivingSpeedListener)
                    device?.removeApplicationField(field)
                }
            }
        }
    }

    private companion object {
        const val SPEED_SID = DrivingSpeedListener.SPEED_SID
        const val GATEWAY_SID = "18daf1d2.5003.0"
        const val SPEED_INTERVAL_MS = 10000 // query every 10 seconds
        const val GATEWAY_INTERVAL_MS = 3000 // keep awake every 3 seconds
    }
}
