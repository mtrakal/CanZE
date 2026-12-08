package lu.fisch.canze.domain.connection

/** Lets a device drop its connection and connect again, e.g. after the dongle stopped answering. */
fun interface ConnectionRestart {
    /** Disconnects (the polled fields stay registered) and connects again. Blocking. */
    fun restart()
}
