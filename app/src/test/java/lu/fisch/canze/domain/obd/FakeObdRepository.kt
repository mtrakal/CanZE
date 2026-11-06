package lu.fisch.canze.domain.obd

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.map

/** Test double: [observe] answers from [values] whenever [emit] is called; [request] from [answers]. */
class FakeObdRepository : ObdRepository {
    val observed = mutableListOf<List<String>>()
    val requests = mutableListOf<FrameId>()
    val answers = mutableMapOf<FrameId, ObdResponse>()
    private val updates = MutableSharedFlow<Map<String, Double>>(replay = 1)

    /** Sends these values (keyed by SID) to every collector; missing SIDs are left out. */
    fun emit(values: Map<String, Double>) {
        updates.tryEmit(values)
    }

    override fun observe(fieldSids: List<String>, intervalMs: Int): Flow<Map<String, Double>> {
        observed += fieldSids
        return updates.map { all -> all.filterKeys { it in fieldSids } }
    }

    override suspend fun request(frame: FrameId, pausePoller: Boolean, updateFields: Boolean): ObdResponse {
        requests += frame
        return answers[frame] ?: ObdResponse.Error("no answer")
    }
}
