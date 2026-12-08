package lu.fisch.canze.domain.obd

/**
 * A frame to request: the CAN id it comes from and, for a diagnostic (ISO-TP) frame, the expected
 * positive response as hex (e.g. "6180"; the request is derived from it).
 */
data class FrameId(val canId: Int, val responseId: String? = null)

/** The answer to a one-off request. */
sealed interface ObdResponse {
    /** The received data as hex. */
    data class Data(val hex: String) : ObdResponse

    /** No answer: no dongle, unknown frame, timeout or a negative response of the ECU. */
    data class Error(val reason: String) : ObdResponse
}
