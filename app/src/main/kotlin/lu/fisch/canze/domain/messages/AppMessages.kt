package lu.fisch.canze.domain.messages

import kotlinx.coroutines.flow.SharedFlow

/**
 * The app-wide [UserMessageBus] until the app has an `AppContainer`: the default for classes
 * that get [UserMessages] injected, and the flow the UI collects.
 */
object AppMessages : UserMessages {
    private val bus = UserMessageBus()

    val messages: SharedFlow<UserMessage>
        get() = bus.messages

    override fun show(message: UserMessage) = bus.show(message)
}
