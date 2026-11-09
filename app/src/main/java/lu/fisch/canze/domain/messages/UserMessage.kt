package lu.fisch.canze.domain.messages

import lu.fisch.canze.domain.settings.AppConstants

/**
 * Who a message is for. The "toast level" setting shows messages up to its value, so ALWAYS
 * messages are always shown (former AppConstants.TOAST_NONE / TOAST_ELM / TOAST_ELMCAR).
 */
enum class MessageLevel(val value: Int) {
    ALWAYS(0),
    DONGLE(1),
    DONGLE_AND_CAR(2),
}

/** A short message for the user (shown as a toast by the UI). */
sealed interface UserMessage {
    val level: MessageLevel

    data class Text(val text: String, override val level: MessageLevel = MessageLevel.ALWAYS) : UserMessage

    /** An Android string resource; the UI resolves it, so the domain stays free of Android. */
    data class Resource(val resId: Int, override val level: MessageLevel = MessageLevel.ALWAYS) : UserMessage
}
