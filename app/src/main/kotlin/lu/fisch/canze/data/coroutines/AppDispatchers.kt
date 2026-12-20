package lu.fisch.canze.data.coroutines

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import lu.fisch.canze.domain.coroutines.DispatcherProvider

/** The dispatchers of the running app: the only place that names `Dispatchers.*`. */
@Suppress("InjectDispatcher") // the one source the container injects everywhere
object AppDispatchers : DispatcherProvider {
    override val default: CoroutineDispatcher = Dispatchers.Default

    override val io: CoroutineDispatcher = Dispatchers.IO

    override val main: CoroutineDispatcher = Dispatchers.Main
}
