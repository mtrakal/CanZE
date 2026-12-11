package lu.fisch.canze.domain.obd

import java.util.Locale

/** Helpers for diagnostic (UDS / KWP2000) messages as hex text. */
object Uds {
    /** First byte of a negative response: `7f`, the service, the reason (NRC). */
    const val NEGATIVE: String = "7f"

    private const val HEX = 16
    private const val NRC_START = 4
    private const val NRC_END = 6

    /** A positive answer has the service byte of the request plus 0x40. */
    private const val ANSWER_OFFSET = 0x40
    private const val BYTE = 0xff

    /** Negative response codes (ISO 14229-1) the diagnostic screens may meet. */
    private val NRC = mapOf(
        "10" to "general reject",
        "11" to "service not supported",
        "12" to "sub-function not supported",
        "13" to "wrong message length",
        "22" to "conditions not correct",
        "31" to "request out of range",
        "33" to "security access denied",
        "72" to "general programming failure",
        "7e" to "not supported in this session",
        "7f" to "service not supported in this session",
    )

    /** "refused (7f2e22: conditions not correct)" for the negative answer [hex]. */
    fun negative(hex: String): String {
        val code = hex.substring(NRC_START.coerceAtMost(hex.length), NRC_END.coerceAtMost(hex.length))
        return "refused ($hex${NRC[code]?.let { ": $it" }.orEmpty()})"
    }

    fun hex(bytes: List<Int>): String = bytes.joinToString("") { "%02x".format(Locale.ROOT, it) }

    /** The bytes of [hex], null if it is not hex (or of odd length). */
    fun bytes(hex: String): List<Int>? = if (hex.length % 2 != 0) null else hex.chunked(2).map { it.toIntOrNull(HEX) ?: return null }

    /**
     * The [ObdRepository.request] "response id" that sends the request [sent]: the request with its
     * service byte minus 0x40 (`2e012210` → `6e012210`), as the device derives the request from it.
     */
    fun requestKey(sent: List<Int>): String = hex(listOf((sent.first() + ANSWER_OFFSET) and BYTE) + sent.drop(1))
}
