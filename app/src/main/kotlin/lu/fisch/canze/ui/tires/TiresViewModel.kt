package lu.fisch.canze.ui.tires

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lu.fisch.canze.domain.coroutines.DispatcherProvider
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.messages.UserMessages
import lu.fisch.canze.domain.tires.ObserveTiresUseCase
import lu.fisch.canze.domain.tires.TiresStatus
import lu.fisch.canze.domain.tires.TpmsUseCase
import lu.fisch.canze.domain.tires.Wheel
import lu.fisch.canze.ui.mvi.MviViewModel

/** Everything the tires screen draws. */
@Immutable
data class TiresState(
    val status: TiresStatus = TiresStatus(),
    /** The sensor id edit fields, in [Wheel] order. */
    val ids: List<String> = List(Wheel.entries.size) { "000000" },
    /** TPMS present: the id fields and the buttons can be used (all disabled before the state is known). */
    val tpmsEnabled: Boolean = false,
)

sealed interface TiresIntent {
    data class EditId(val wheel: Wheel, val text: String) : TiresIntent

    data object Read : TiresIntent

    data object Write : TiresIntent

    /** "Save to A" / "Save to B". */
    data class Save(val set: String) : TiresIntent

    /** "Load from A" / "Load from B". */
    data class Load(val set: String) : TiresIntent

    data object Swap : TiresIntent
}

/** The tires screen has no one-off effects of its own (its messages go to [UserMessages]). */
sealed interface TiresEffect

/**
 * `TiresActivity` as a ViewModel: tire values while visible; the TPMS state enables the id fields
 * and buttons (and reads the ids once it is known to be there); reads and writes run on [dispatchers].
 */
class TiresViewModel(
    observeTires: ObserveTiresUseCase,
    private val tpms: TpmsUseCase,
    private val messages: UserMessages,
    private val dispatchers: DispatcherProvider,
) : MviViewModel<TiresState, TiresIntent, TiresEffect>() {

    private val ids = MutableStateFlow(List(Wheel.entries.size) { "000000" })
    private val tpmsEnabled = MutableStateFlow(false)

    /** The last TPMS state handled: -2 nothing yet, -1 "not known yet, do not toast". */
    private var previousState = UNINITIALIZED

    override val state: StateFlow<TiresState> = combine(
        observeTires().onEach { status -> status.tpmsState?.let { tpmsState(it) } }.flowOn(dispatchers.io),
        ids,
        tpmsEnabled,
    ) { status, ids, enabled -> TiresState(status, ids, enabled) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), TiresState())

    init {
        // initialize to "no TPMS, but don't toast that": fields and buttons disabled
        tpmsState(UNKNOWN)
    }

    override fun onIntent(intent: TiresIntent) {
        when (intent) {
            is TiresIntent.EditId -> ids.update { it.toMutableList().apply { this[intent.wheel.ordinal] = intent.text } }

            TiresIntent.Read -> read()

            TiresIntent.Write -> {
                val current = ids.value
                viewModelScope.launch(dispatchers.io) { tpms.write(current) }
            }

            is TiresIntent.Save -> {
                val current = ids.value
                viewModelScope.launch(dispatchers.io) { tpms.save(intent.set, current) }
            }

            is TiresIntent.Load -> viewModelScope.launch(dispatchers.io) { tpms.load(intent.set)?.let { ids.value = it } }

            TiresIntent.Swap -> ids.value = TpmsUseCase.swap(ids.value)
        }
    }

    private fun read() {
        viewModelScope.launch(dispatchers.io) { ids.value = tpms.read() }
    }

    /** `TiresActivity.tpmsState`: only a change counts, and only with a BCM and a dongle. */
    private fun tpmsState(state: Int) {
        if (state == previousState || !tpms.available) return
        previousState = state
        tpmsEnabled.value = state == PRESENT
        // do not use !enabled: an unknown state (-1) must not toast
        when (state) {
            ABSENT -> messages.show(UserMessage.Text("Your car has no TPMS system", MessageLevel.ALWAYS))
            PRESENT -> read()
        }
    }

    private companion object {
        const val UNINITIALIZED = -2
        const val UNKNOWN = -1
        const val ABSENT = 0
        const val PRESENT = 1
    }
}
