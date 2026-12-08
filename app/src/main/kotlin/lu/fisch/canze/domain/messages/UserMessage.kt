package lu.fisch.canze.domain.messages

/** A short message for the user (shown as a toast by the UI). */
sealed interface UserMessage {
    val level: MessageLevel

    data class Text(val text: String, override val level: MessageLevel = MessageLevel.ALWAYS) : UserMessage

    /** An Android string resource; the UI resolves it, so the domain stays free of Android. */
    data class Resource(val resId: Int, override val level: MessageLevel = MessageLevel.ALWAYS) : UserMessage
}
