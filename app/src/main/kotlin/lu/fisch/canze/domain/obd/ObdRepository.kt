package lu.fisch.canze.domain.obd

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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

    /**
     * As [observe], but the fields stay polled when a screen clears its fields: application fields
     * of the device, for Android Auto, which shows values while no phone screen is open.
     */
    fun observeInBackground(fieldSids: List<String>, intervalMs: Int): Flow<Map<String, Double>> =
        observe(fieldSids, intervalMs)

    /** As [observe] for text fields (VIN, serial numbers): their text, "" while there is none. */
    fun observeText(fieldSids: List<String>, intervalMs: Int = INTERVAL_FRAME_RATE): Flow<Map<String, String>>

    /**
     * As [observe], with what a screen needs to show each value as its field definition says: the
     * decimals and, for a field with a value list ("0:Off;1:On"), the list entry of the value. The
     * default knows no definitions (no decimals, no lists).
     */
    fun observeReadings(fieldSids: List<String>, intervalMs: Int = INTERVAL_FRAME_RATE): Flow<Map<String, FieldReading>> =
        observe(fieldSids, intervalMs).map { values -> values.mapValues { FieldReading(it.value) } }

    /**
     * Sends one request and returns the answer (diagnostics, firmware versions, reading all data).
     * Runs on a background thread.
     *
     * [pausePoller]: stop the poller for the request and start it again afterwards. Pass false when
     * the screen has stopped the poller itself for a series of requests.
     * [updateFields]: decode a successful answer into the fields of the frame (their listeners and
     * [observe] flows get the new values).
     *
     * A frame that is not defined for the car but has a response id is built on the fly for the
     * ECU sending on [FrameId.canId] (e.g. writing values).
     */
    suspend fun request(frame: FrameId, pausePoller: Boolean = true, updateFields: Boolean = false): ObdResponse

    /**
     * As [request] for the ECU at [ecu], also one the car definitions do not know. [responseId] is the
     * positive answer the request is built from, as in [FrameId] (`626c6f` sends `226c6f`).
     */
    suspend fun request(ecu: EcuAddress, responseId: String): ObdResponse = request(FrameId(ecu.fromId, responseId))

    companion object {
        /** Poll a field as often as its frame is sent (same as `Device.INTERVAL_ASAP`). */
        const val INTERVAL_FRAME_RATE: Int = 0
    }
}
