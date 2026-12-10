package lu.fisch.canze.ui.research

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import lu.fisch.canze.domain.research.ResearchField
import lu.fisch.canze.domain.research.ResearchUseCase
import lu.fisch.canze.ui.mvi.MviViewModel

/** One row of the research table: "name (unit)" and the value ("-" until the first update). */
@Immutable
data class ResearchRow(val label: String = "", val value: String = "")

/** Everything the research screen draws: always the 20 rows of the layout, empty ones without a field. */
@Immutable
data class ResearchState(val rows: List<ResearchRow> = List(ResearchUseCase.SHOWN_FIELDS) { ResearchRow() })

/** The research screen has no user actions. */
sealed interface ResearchIntent

sealed interface ResearchEffect {
    /** No usable `_Research.csv` (the toast has been shown): leave the screen, as the activity finished itself. */
    data object Close : ResearchEffect
}

/**
 * `ResearchActivity` as a ViewModel: loading the research fields when the screen opens (on [io]),
 * their values while it is visible, the car's fields again after it is cleared (in [cleanupScope],
 * which outlives the ViewModel).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ResearchViewModel(private val research: ResearchUseCase, private val cleanupScope: CoroutineScope, io: CoroutineDispatcher = Dispatchers.IO) :
    MviViewModel<ResearchState, ResearchIntent, ResearchEffect>() {

    private val fields = MutableStateFlow<List<ResearchField>?>(null)

    private val started: Job = viewModelScope.launch(io) {
        val loaded = research.start()
        if (loaded == null) sendEffect(ResearchEffect.Close) else fields.value = loaded
    }

    override val state: StateFlow<ResearchState> = fields
        .filterNotNull()
        .flatMapLatest { loaded -> research.observe(loaded).map { values -> stateOf(loaded, values) } }
        .flowOn(io)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ResearchState())

    override fun onIntent(intent: ResearchIntent) = Unit

    override fun onCleared() {
        cleanupScope.launch {
            started.join()
            research.finish()
        }
    }

    companion object {
        /** The first 20 fields with their texts, then empty rows. */
        fun stateOf(fields: List<ResearchField>, values: Map<String, String>): ResearchState {
            val shown = fields.take(ResearchUseCase.SHOWN_FIELDS).map { ResearchRow(it.label, values[it.sid] ?: "-") }
            return ResearchState(shown + List(ResearchUseCase.SHOWN_FIELDS - shown.size) { ResearchRow() })
        }
    }
}
