package lu.fisch.canze.ui.mvi

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Base of the screen ViewModels (MVI):
 * - [state]: everything the screen draws, one immutable `…State`;
 * - [onIntent]: everything the user does, one `…Intent` per action;
 * - [effects]: one-off events the UI carries out (open a link, a toast, navigation), delivered once.
 *
 * Build [state] from the use case flows with `stateIn(viewModelScope, WhileSubscribed(…), initial)`,
 * so the fields are polled only while the screen is visible.
 */
abstract class MviViewModel<S, I, E> : ViewModel() {
    abstract val state: StateFlow<S>

    private val effectChannel = Channel<E>(Channel.BUFFERED)
    val effects: Flow<E> = effectChannel.receiveAsFlow()

    abstract fun onIntent(intent: I)

    protected fun sendEffect(effect: E) {
        effectChannel.trySend(effect)
    }

    companion object {
        /** Keep collecting through a configuration change, stop shortly after the screen is gone. */
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
