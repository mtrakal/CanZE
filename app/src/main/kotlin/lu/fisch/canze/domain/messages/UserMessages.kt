package lu.fisch.canze.domain.messages

/** Where the device and data layers send messages for the user. Never blocks the caller. */
interface UserMessages {
    fun show(message: UserMessage)
}
