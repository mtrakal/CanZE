package lu.fisch.canze.data.obd

import kotlinx.coroutines.withContext
import lu.fisch.canze.devices.Device
import lu.fisch.canze.domain.coroutines.DispatcherProvider
import lu.fisch.canze.domain.obd.PollerControl

/** [PollerControl] over the current [Device], as the activities called it (on a background thread). */
class DevicePollerControl(
    private val device: () -> Device?,
    private val registerApplicationFields: () -> Unit = {},
    private val dispatchers: DispatcherProvider,
) : PollerControl {
    override val hasDevice: Boolean
        get() = device() != null

    override suspend fun stop() = withContext(dispatchers.io) {
        device()?.stopAndJoin()
        Unit
    }

    override suspend fun initDevice(): Boolean = withContext(dispatchers.io) { device()?.initDevice(1) == true }

    override suspend fun restart() = withContext(dispatchers.io) {
        val current = device()
        if (current != null) {
            current.initConnection()
            registerApplicationFields()
        }
    }
}
