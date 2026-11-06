package lu.fisch.canze.domain.obd

import kotlinx.coroutines.flow.Flow

/** Values read from the car through the dongle. */
interface ObdRepository {

    /**
     * The values of the fields with these SIDs (e.g. "7ec.623206.24"), keyed by the SID as given.
     *
     * While the flow is collected the fields are polled every [intervalMs] ms
     * ([INTERVAL_FRAME_RATE]: as often as the frame definition says). The flow emits the current
     * values first (NaN while a field has none yet), then the whole map again after every update;
     * a slow collector only gets the newest map. SIDs the car does not have are left out.
     */
    fun observe(fieldSids: List<String>, intervalMs: Int = INTERVAL_FRAME_RATE): Flow<Map<String, Double>>

    companion object {
        /** Poll a field as often as its frame is sent (same as `Device.INTERVAL_ASAP`). */
        const val INTERVAL_FRAME_RATE: Int = 0
    }
}
