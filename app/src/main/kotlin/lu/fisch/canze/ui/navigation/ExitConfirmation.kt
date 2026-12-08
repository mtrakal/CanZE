package lu.fisch.canze.ui.navigation

/**
 * Back twice to leave the app from the main menu: the first press arms it (the caller shows a hint),
 * a second press within [windowMs] leaves. [now] is the clock in milliseconds.
 */
class ExitConfirmation(private val windowMs: Long = EXIT_WINDOW_MS, private val now: () -> Long = System::currentTimeMillis) {
    private var armedAt: Long? = null

    /** True when this press leaves the app, false when it only armed the exit. */
    fun press(): Boolean {
        val time = now()
        val armed = armedAt
        return if (armed != null && time - armed <= windowMs) {
            armedAt = null
            true
        } else {
            armedAt = time
            false
        }
    }

    private companion object {
        const val EXIT_WINDOW_MS = 2_000L
    }
}
