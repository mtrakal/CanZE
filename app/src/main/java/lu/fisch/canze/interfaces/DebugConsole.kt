package lu.fisch.canze.interfaces

/** The debug console of the open screen: messages go to its listener, lost while none is set. */
interface DebugConsole {
    /** Sets the listener that shows the messages; null removes it. */
    fun setDebugListener(debugListener: DebugListener?)

    /** Replaces the text shown in the console. */
    fun dropDebugMessage(msg: String?)

    /** Adds text to the console. */
    fun appendDebugMessage(msg: String?)
}
