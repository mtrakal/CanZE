package lu.fisch.canze.domain.coroutines

import kotlinx.coroutines.CoroutineDispatcher

/**
 * Routes every dispatcher to [dispatcher] (a test dispatcher), so the test scheduler drives the
 * coroutines under test instead of racing them. Pass the dispatcher `Dispatchers.setMain` got, then
 * `viewModelScope` and the work on `dispatchers.io` share one scheduler.
 */
class TestDispatcherProvider(dispatcher: CoroutineDispatcher) : DispatcherProvider {
    override val default: CoroutineDispatcher = dispatcher

    override val io: CoroutineDispatcher = dispatcher

    override val main: CoroutineDispatcher = dispatcher
}
