package lu.fisch.canze.domain.research

import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.domain.obd.PollerControl

/**
 * The research screen (`ResearchActivity`): the fields of the user's `_Research.csv` replace the
 * car's, all of them are polled as fast as their frames come with the field log on, the screen
 * shows the first [SHOWN_FIELDS]. [start] when the screen opens, [finish] when it closes.
 */
class ResearchUseCase(
    private val obd: ObdRepository,
    private val definitions: ResearchDefinitions,
    private val poller: PollerControl,
    private val messages: UserMessages,
) {
    /** The field log setting before the screen switched it on. */
    private var savedFieldLogMode = false

    /** Loads the research fields and polls them; null (and a toast) if there is no usable file. */
    suspend fun start(): List<ResearchField>? {
        savedFieldLogMode = definitions.fieldLogMode
        // stop the poller thread
        poller.stop()
        return when (val load = definitions.load()) {
            is ResearchLoad.Failed -> {
                messages.show(UserMessage.Text(load.message, MessageLevel.ALWAYS))
                null
            }

            is ResearchLoad.Loaded -> {
                // force field logging mode on (previous mode was already saved)
                definitions.fieldLogMode = true
                poller.restart()
                load.fields
            }
        }
    }

    /**
     * The value texts of [fields] by SID, once a field has been updated (before that the screen
     * shows "-"): text fields as they are, numbers with their decimals, "Nan" for no value.
     */
    fun observe(fields: List<ResearchField>): Flow<Map<String, String>> {
        val texts = fields.filter { it.isString }.map { it.sid }
        val numbers = fields.filterNot { it.isString }
        val decimals = numbers.associate { it.sid to it.decimals }
        return combine(
            obd.observe(numbers.map { it.sid }).updated { sid, value -> numberText(value, decimals[sid] ?: 0) },
            obd.observeText(texts).updated { _, value -> value },
        ) { numberTexts, textTexts -> numberTexts + textTexts }
    }

    /** The screen closed: the car's definitions and field log setting again, the poller restarted. */
    suspend fun finish() {
        poller.stop()
        definitions.restore()
        definitions.fieldLogMode = savedFieldLogMode
        poller.restart()
    }

    companion object {
        /** `textResL00` … `textResL19`: the rows of the screen; further fields are only logged. */
        const val SHOWN_FIELDS = 20

        /** As `ResearchActivity.onFieldUpdateEvent`. */
        fun numberText(value: Double, decimals: Int): String =
            if (value.isNaN()) "Nan" else String.format(Locale.getDefault(), "%." + decimals + "f", value)

        /**
         * The texts of the values that changed since the first map (the current values when polling
         * starts), kept once shown; an empty map first.
         */
        private fun <T> Flow<Map<String, T>>.updated(text: (String, T) -> String): Flow<Map<String, String>> = flow {
            emit(emptyMap())
            var previous: Map<String, T>? = null
            val shown = LinkedHashMap<String, String>()
            collect { values ->
                val last = previous
                if (last != null) {
                    for ((sid, value) in values) if (last[sid] != value) shown[sid] = text(sid, value)
                }
                previous = values
                emit(LinkedHashMap(shown))
            }
        }
    }
}
