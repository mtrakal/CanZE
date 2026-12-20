package lu.fisch.canze.domain.coroutines

import kotlinx.coroutines.CoroutineDispatcher

/**
 * The dispatchers a class may run work on, injected as one dependency from the `AppContainer`.
 *
 * Inject this instead of naming `Dispatchers.*`: every coroutine of the app then runs on the same
 * dispatchers, and a unit test replaces them all with its test dispatcher (`TestDispatcherProvider`),
 * so no coroutine escapes the test scheduler.
 *
 * This is about where work runs, not how long it lives: launch in the scope that owns the work
 * (`viewModelScope.launch(dispatchers.io)`); work that has to outlive a screen goes to the one
 * application scope, `AppContainer.backgroundScope`. No `GlobalScope`, no scopes of their own.
 */
interface DispatcherProvider {
    /** CPU-intensive work. */
    val default: CoroutineDispatcher

    /** Blocking work: the dongle, files, the database. */
    val io: CoroutineDispatcher

    /** The UI thread. */
    val main: CoroutineDispatcher
}
