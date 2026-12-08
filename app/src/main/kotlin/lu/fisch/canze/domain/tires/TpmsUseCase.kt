package lu.fisch.canze.domain.tires

import java.util.Locale
import kotlinx.coroutines.delay
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.domain.obd.FrameDefinitions
import lu.fisch.canze.domain.obd.FrameId
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.ObdResponse
import lu.fisch.canze.domain.obd.PollerControl

/**
 * Reading and writing the TPMS sensor ids of the BCM, as `TiresActivity` did (the requests pause the
 * poller), plus the sensor id sets A / B in files. Ids are hex texts in [Wheel] order, as the edit
 * fields hold them. The user hears about every step through [messages].
 */
class TpmsUseCase(
    private val obd: ObdRepository,
    private val frames: FrameDefinitions,
    private val poller: PollerControl,
    private val sets: TpmsSets,
    private val messages: UserMessages,
    /** The CAN id of the BCM, 0 if the car has none. */
    private val bcmFromId: () -> Int,
    private val logger: Logger = AppLog,
    private val pause: suspend (Long) -> Unit = { delay(it) },
) {
    /** The ids can be read and written: the car has a BCM and a dongle is configured. */
    val available: Boolean
        get() = bcmFromId() != 0 && poller.hasDevice

    /** Reads the ids ("000000" each when that is not possible) and says so. */
    suspend fun read(): List<String> {
        val ids = readIds()
        show("TPMS sensors read")
        return ids.map { idText(it) }
    }

    /** Writes [ids] (three tries, each checked by reading the ids back). */
    suspend fun write(ids: List<String>) {
        val written = ids.map { parse(it) }.withBit23()
        val fromId = bcmFromId()
        // (as the activity: after setting bit 23 neither check can fail)
        val problem = when {
            fromId == 0 -> ""
            written.any { it == -1 } -> "Those are not all valid hex values"
            written.all { it == 0 } -> "All values are 0"
            else -> null
        }
        if (problem != null) {
            if (problem.isNotEmpty()) show(problem)
            return
        }
        when (writeTries(fromId, written)) {
            true -> show("TPMS sensors written. Read again to verify")
            false -> show("Failed to write all TPMS sensors")
            null -> Unit // the dongle went away
        }
    }

    /** Up to three tries of writing and reading back: true when they match, null without a dongle. */
    private suspend fun writeTries(fromId: Int, written: List<Int>): Boolean? {
        var outcome: Boolean? = false
        var tries = 0
        while (tries < WRITE_TRIES && outcome == false) {
            outcome = when {
                !writeValves(fromId, written) -> null
                sameIds(readIds(), written) -> true
                else -> false.also { pause(PAUSE_MS) }
            }
            tries++
        }
        return outcome
    }

    /** Writes every valve with an id; false if the dongle is gone. */
    private suspend fun writeValves(fromId: Int, written: List<Int>): Boolean {
        for ((index, id) in written.withIndex()) {
            if (id != 0) {
                if (!poller.hasDevice) return false
                writeOne(fromId, index, id)
                pause(PAUSE_MS)
            }
        }
        return true
    }

    /** The ids of set [set] (null and a message if the file cannot be read). */
    fun load(set: String): List<String>? = when (val result = sets.load(set)) {
        is TpmsSetResult.Loaded -> result.ids.map { it.take(ID_LENGTH) }
        else -> null.also { showFileProblem(result) }
    }

    fun save(set: String, ids: List<String>) {
        showFileProblem(sets.save(set, ids))
    }

    private suspend fun writeOne(fromId: Int, index: Int, id: Int) {
        val request = FrameId(fromId, String.format(Locale.getDefault(), "7b5e%02x%06x", index + 1, id))
        when (val answer = obd.request(request, pausePoller = true)) {
            is ObdResponse.Error -> show("Could not write TPMS valve $index:${answer.reason}")

            is ObdResponse.Data ->
                if (!answer.hex.startsWith(WRITE_ANSWER)) {
                    show("Could not write TPMS valve $index:${answer.hex}")
                } else {
                    show("Wrote TPMS valve $index")
                }
        }
    }

    /** `readTpms`: the four ids with bit 23 set, zeros when they could not be read. */
    private suspend fun readIds(): List<Int> {
        val fromId = bcmFromId()
        val frame = FrameId(fromId, READ_IDS)
        val ids = MutableList(Wheel.entries.size) { 0 }
        when {
            fromId == 0 -> Unit

            frames.find(frame) == null -> logger.d("frame does not exist:" + Integer.toHexString(fromId) + "." + READ_IDS)

            // this should not happen as the menu checks the device, but it does
            !poller.hasDevice -> Unit

            else -> when (val answer = obd.request(frame, pausePoller = true, updateFields = true)) {
                is ObdResponse.Error -> show("Could not read TPMS sensors:" + answer.reason)
                is ObdResponse.Data -> return readFields(frame)
            }
        }
        return ids
    }

    private fun readFields(frame: FrameId): List<Int> {
        val ids = MutableList(Wheel.entries.size) { 0 }
        for (field in frames.find(frame)?.fields.orEmpty()) {
            val index = ID_START_BITS.indexOf(field.from)
            if (index >= 0) ids[index] = field.value.toInt()
        }
        return ids.withBit23()
    }

    private fun showFileProblem(result: TpmsSetResult) {
        when (result) {
            is TpmsSetResult.CantAccess -> show("Can't access file " + result.fileName)
            is TpmsSetResult.WrongFormat -> show("Wrong format in file " + result.fileName)
            else -> Unit
        }
    }

    private fun show(text: String) = messages.show(UserMessage.Text(text, MessageLevel.ALWAYS))

    companion object {
        /** The response of "read the TPMS ids". */
        const val READ_IDS = "6171"

        /** Positive answer to a write ("7b5e" + valve + id). */
        const val WRITE_ANSWER = "7b5e"
        const val WRITE_TRIES = 3
        const val PAUSE_MS = 250L

        /** Six hex digits per id (`android:maxLength="6"`). */
        const val ID_LENGTH = 6

        /** Where the four ids start in the answer of [READ_IDS]. */
        private val ID_START_BITS = listOf(24, 48, 72, 96)
        private const val BIT_23 = 0x800000
        private const val LOW_23_BITS = 0x7fffff

        /** Front and rear swapped (FL ↔ RL, FR ↔ RR), as hex ids with bit 23 set. */
        fun swap(ids: List<String>): List<String> = ids.map { parse(it) }.withBit23().reversed().map { idText(it) }

        /** `simpleIntParse`: hex, -1 if it is none. */
        fun parse(text: String): Int = text.toIntOrNull(HEX) ?: -1

        fun idText(id: Int): String = String.format(Locale.getDefault(), "%06X", id)

        /** `bit23on`. */
        fun List<Int>.withBit23(): List<Int> = map { BIT_23 or (it and LOW_23_BITS) }

        /** `compareTpms`: all four read, all four non-zero, all equal. */
        fun sameIds(read: List<Int>, written: List<Int>): Boolean =
            read.indices.all { read[it] != 0 && written[it] != 0 && read[it] == written[it] }

        private const val HEX = 16
    }
}
