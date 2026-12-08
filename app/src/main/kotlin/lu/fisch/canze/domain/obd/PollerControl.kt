package lu.fisch.canze.domain.obd

import lu.fisch.canze.CanZeApplication

/**
 * The poller of the configured dongle, for screens that stop it to send their own requests
 * (firmware versions, research, TPMS) and start it again when they close.
 */
interface PollerControl {
    /** A dongle is configured (`CanZeApplication.container.device != null`). */
    val hasDevice: Boolean

    /** Stops the poller and waits until it has stopped (`Device.stopAndJoin`). */
    suspend fun stop()

    /** Re-initialises the dongle for a series of requests (`Device.initDevice(1)`); false if that fails or there is none. */
    suspend fun initDevice(): Boolean

    /** Starts the poller again with the application-wide fields (`initConnection` + `registerApplicationFields`), if there is a dongle. */
    suspend fun restart()
}
