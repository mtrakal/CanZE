package lu.fisch.canze.bluetooth

import io.kotest.core.spec.style.ShouldSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify

/** Opening the settings must not wait for a dongle out of range, nor cut a link that is up. */
class CancelConnectTest :
    ShouldSpec({
        should("end a connect that is still trying") {
            val bluetooth = mockk<BluetoothManager>(relaxed = true) { every { isConnected } returns false }

            bluetooth.cancelConnect()

            verify { bluetooth.disconnect() }
        }

        should("leave a link that is up to the connection lane") {
            val bluetooth = mockk<BluetoothManager>(relaxed = true) { every { isConnected } returns true }

            bluetooth.cancelConnect()

            verify(exactly = 0) { bluetooth.disconnect() }
        }
    })
