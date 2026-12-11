package lu.fisch.canze.ui.ddt

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lu.fisch.canze.domain.ddt.DdtBrowserUseCase
import lu.fisch.canze.domain.ddt.DdtDefinitions
import lu.fisch.canze.domain.ddt.DdtEcu
import lu.fisch.canze.domain.ddt.DdtReading
import lu.fisch.canze.domain.ddt.DdtRequest
import lu.fisch.canze.ui.mvi.MviViewModel

@Immutable
data class DdtState(
    /** The ECU definition the user opened, null before. */
    val ecu: DdtEcu? = null,
    val loading: Boolean = false,
    val loadFailure: String? = null,
    /** Shows the requests whose name contains this text (any case). */
    val filter: String = "",
    /** The request being sent, by name; one at a time, they share the dongle. */
    val running: String? = null,
    /** The last answer of each request sent, by request name. */
    val readings: Map<String, DdtReading> = emptyMap(),
) {
    val requests: List<DdtRequest>
        get() = ecu?.requests.orEmpty().filter { it.name.lowercase(Locale.ROOT).contains(filter.trim().lowercase(Locale.ROOT)) }
}

sealed interface DdtIntent {
    /** Opens the definition at [location] (a content URI from the file picker). */
    data class Open(val location: String) : DdtIntent

    data class Filter(val text: String) : DdtIntent

    /** Sends the read request [name] of the open ECU. */
    data class Read(val name: String) : DdtIntent
}

sealed interface DdtEffect

/** The ECU definitions the user imports (DDT4All JSON): their read requests, sent on demand. */
class DdtViewModel(private val definitions: DdtDefinitions, private val browser: DdtBrowserUseCase, private val io: CoroutineDispatcher = Dispatchers.IO) :
    MviViewModel<DdtState, DdtIntent, DdtEffect>() {

    private val mutableState = MutableStateFlow(DdtState())
    override val state: StateFlow<DdtState> = mutableState.asStateFlow()

    override fun onIntent(intent: DdtIntent) {
        when (intent) {
            is DdtIntent.Open -> open(intent.location)
            is DdtIntent.Filter -> mutableState.update { it.copy(filter = intent.text) }
            is DdtIntent.Read -> read(intent.name)
        }
    }

    private fun open(location: String) {
        if (mutableState.value.loading) return
        mutableState.update { it.copy(loading = true, loadFailure = null) }
        viewModelScope.launch(io) {
            definitions.open(location).fold(
                onSuccess = { ecu -> mutableState.update { DdtState(ecu = ecu) } },
                onFailure = { e -> mutableState.update { it.copy(loading = false, loadFailure = e.message ?: e.javaClass.simpleName) } },
            )
        }
    }

    private fun read(name: String) {
        val current = mutableState.value
        val ecu = current.ecu ?: return
        val request = ecu.request(name)
        if (request == null || current.running != null) return
        mutableState.update { it.copy(running = name) }
        viewModelScope.launch(io) {
            try {
                val reading = browser.read(ecu, request)
                mutableState.update { it.copy(readings = it.readings + (name to reading)) }
            } finally {
                mutableState.update { it.copy(running = null) }
            }
        }
    }
}
