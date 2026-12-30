package lu.fisch.canze.ui.main

import lu.fisch.canze.AppContainer
import lu.fisch.canze.database.CanzeDataSource

/**
 * Stops the dongle (or the demo device) and switches the demo mode on or off; the next settings load then makes the
 * demo device or the dongle. Leaving the demo puts the stored values back (the history gets nothing). Blocks: call it on
 * the connection lane, after `BluetoothManager.cancelConnect`.
 */
fun switchDemo(container: AppContainer, start: Boolean) {
    container.device?.let { device ->
        device.stopAndJoin()
        device.clearFields()
        device.disconnect()
    }
    container.bluetoothManager.disconnect()
    if (!start) {
        // still in demo mode: putting the stored values back writes nothing to the history
        val fields = container.fields
        for (i in 0..<fields.size()) {
            val field = fields.get(i)
            field?.setCalculatedValue(CanzeDataSource.instance?.getLast(field.sID) ?: Double.NaN)
        }
    }
    container.appState.demoMode = start
}
