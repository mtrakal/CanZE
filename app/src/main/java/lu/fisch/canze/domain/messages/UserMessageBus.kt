package lu.fisch.canze.domain.messages

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * [UserMessages] as a hot flow: producers (any thread, e.g. the poller) call [show], the UI
 * collects [messages]. Like the former toasts, a message nobody collects is dropped, and a burst
 * keeps the newest messages instead of blocking the producer.
 */
class UserMessageBus : UserMessages {
    private val flow = MutableSharedFlow<UserMessage>(
        extraBufferCapacity = BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    val messages: SharedFlow<UserMessage> = flow.asSharedFlow()

    override fun show(message: UserMessage) {
        flow.tryEmit(message)
    }

    private companion object {
        const val BUFFER = 16
    }
}
