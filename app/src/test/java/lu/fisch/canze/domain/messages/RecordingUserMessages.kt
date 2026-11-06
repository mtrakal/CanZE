package lu.fisch.canze.domain.messages

/** Test double: remembers every message, thread safe. */
class RecordingUserMessages : UserMessages {
    private val shown = mutableListOf<UserMessage>()

    val messages: List<UserMessage>
        get() = synchronized(shown) { shown.toList() }

    override fun show(message: UserMessage) {
        synchronized(shown) { shown.add(message) }
    }
}
