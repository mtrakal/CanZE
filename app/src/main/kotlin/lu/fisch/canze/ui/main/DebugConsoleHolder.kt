package lu.fisch.canze.ui.main

import lu.fisch.canze.interfaces.DebugConsole
import lu.fisch.canze.interfaces.DebugListener

/** The debug console of the open screen: the messages go to its listener and are lost while there is none. */
class DebugConsoleHolder : DebugConsole {
    private var debugListener: DebugListener? = null

    override fun setDebugListener(debugListener: DebugListener?) {
        this.debugListener = debugListener
    }

    override fun dropDebugMessage(msg: String?) {
        debugListener?.dropDebugMessage(msg)
    }

    override fun appendDebugMessage(msg: String?) {
        debugListener?.appendDebugMessage(msg)
    }
}
