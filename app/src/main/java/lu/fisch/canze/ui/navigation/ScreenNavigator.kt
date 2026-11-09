package lu.fisch.canze.ui.navigation

import androidx.navigation3.runtime.NavKey

/**
 * Lets the activity (outside of the composition) open screens on the Navigation 3 back stack of
 * [CanzeNavigation] and tells it which screen is open on top of [Screen.Home].
 *
 * The *entry screen* is the screen directly above the main menu (null while the menu is shown);
 * screens opened from the entry screen (a widget, the sub screens of the settings) do not change it.
 * [onOpened] and [onClosed] get the entry screen that appeared or went away, on the thread that
 * changed the stack. A change from one entry screen to another reports the close first.
 */
class ScreenNavigator(private val onOpened: (Screen) -> Unit = {}, private val onClosed: (Screen) -> Unit = {}) {
    @Suppress("DoubleMutabilityForCollection")
    private var stack: MutableList<NavKey>? = null
    private val pending = ArrayDeque<Screen>()
    private var reported: Screen? = null

    /** The screen above the main menu, null while the menu itself is shown. */
    val entry: Screen?
        get() = stack?.let(::entryOf) ?: reported

    /** Opens [screen] on top of the current one; queued until the back stack exists (activity start). */
    fun open(screen: Screen) {
        val current = stack
        if (current == null) {
            pending.addLast(screen)
        } else {
            current.add(screen)
            sync()
        }
    }

    /** Closes every screen above the main menu. */
    fun popToHome() {
        pending.clear()
        val current = stack ?: return
        while (current.size > 1) current.removeAt(current.lastIndex)
        sync()
    }

    internal fun attach(backStack: MutableList<NavKey>) {
        stack = backStack
        while (pending.isNotEmpty()) backStack.add(pending.removeFirst())
        sync()
    }

    internal fun detach() {
        stack = null
    }

    /** Reports an entry screen change once; also called when the back stack changed in the composition. */
    internal fun sync() {
        val now = stack?.let(::entryOf)
        if (stack == null || now == reported) return
        val before = reported
        reported = now
        if (before != null) onClosed(before)
        if (now != null) onOpened(now)
    }

    private fun entryOf(keys: List<NavKey>): Screen? = keys.getOrNull(1) as? Screen
}
