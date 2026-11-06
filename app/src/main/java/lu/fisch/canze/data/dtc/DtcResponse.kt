package lu.fisch.canze.data.dtc

/**
 * One 4-byte block of a "read DTC information" answer (`59 02 ff` + blocks): 2 bytes DTC, 1 byte
 * test, 1 byte status flags. [flags] is null when the block cannot be decoded.
 */
internal data class DtcBlock(val code: String, val raw: String, val flags: Int?, val error: String?)

internal object DtcResponse {
    /** Positive response to "read DTC information" (service 0x19). */
    const val POSITIVE_READ = "59"

    /** Positive response to "clear DTC information" (service 0x14). */
    const val POSITIVE_CLEAR = "54"

    /** Status of a DTC that exists but was never tested (or not since the last clear). */
    fun isNeverTested(flags: Int) = flags == 0x50 || flags == 0x10

    /** The blocks after the 3 response bytes; a trailing incomplete block is ignored. */
    fun blocks(answer: String): List<DtcBlock> {
        val blocks = mutableListOf<DtcBlock>()
        var i = 6
        while (i < answer.length - 7) {
            val raw = answer.substring(i, i + 8)
            blocks += try {
                DtcBlock(raw.substring(0, 6), raw, raw.substring(6, 8).toInt(16), null)
            } catch (e: NumberFormatException) {
                DtcBlock(raw.substring(0, 6), raw, null, e.message)
            }
            i += 8
        }
        return blocks
    }
}
