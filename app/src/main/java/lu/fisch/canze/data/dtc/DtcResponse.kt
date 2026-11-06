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

    /** Status flags of a DTC that exists but was never tested (or not since the last clear). */
    private const val NOT_TESTED = 0x50
    private const val NOT_TESTED_SINCE_CLEAR = 0x10

    /** Hex characters: the 3 response bytes before the blocks, a block, its DTC and test part. */
    private const val HEADER = 6
    private const val BLOCK = 8
    private const val CODE = 6
    private const val HEX = 16

    fun isNeverTested(flags: Int) = flags == NOT_TESTED || flags == NOT_TESTED_SINCE_CLEAR

    /** The blocks after the 3 response bytes; a trailing incomplete block is ignored. */
    fun blocks(answer: String): List<DtcBlock> {
        val blocks = mutableListOf<DtcBlock>()
        var i = HEADER
        while (i < answer.length - (BLOCK - 1)) {
            val raw = answer.substring(i, i + BLOCK)
            blocks += try {
                DtcBlock(raw.substring(0, CODE), raw, raw.substring(CODE, BLOCK).toInt(HEX), null)
            } catch (e: NumberFormatException) {
                DtcBlock(raw.substring(0, CODE), raw, null, e.message)
            }
            i += BLOCK
        }
        return blocks
    }
}
