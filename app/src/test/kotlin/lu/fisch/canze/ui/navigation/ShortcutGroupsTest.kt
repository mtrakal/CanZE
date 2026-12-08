package lu.fisch.canze.ui.navigation

import android.app.Application
import android.view.KeyEvent
import lu.fisch.canze.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The Keyboard Shortcut Helper lists exactly the shortcuts [shortcutAction] handles. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ShortcutGroupsTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test
    fun modern_listsTheBarItemsAndBack() {
        val shortcuts = shortcutGroups(context, modern = true).single().items

        assertEquals(TopLevel.entries.map { context.getString(it.title) } + context.getString(R.string.navigate_up), shortcuts.map { it.label })
        shortcuts.forEach { info ->
            val ctrl = info.modifiers and KeyEvent.META_CTRL_ON != 0
            val alt = info.modifiers and KeyEvent.META_ALT_ON != 0
            val action = shortcutAction(info.keycode, ctrl, alt, shift = false, modern = true)
            val expected = TopLevel.entries.firstOrNull { context.getString(it.title) == info.label }?.let(ShortcutAction::Open) ?: ShortcutAction.Back
            assertEquals(expected, action)
        }
    }

    @Test
    fun classic_listsOnlyBack() {
        val shortcuts = shortcutGroups(context, modern = false).single().items

        assertEquals(listOf(context.getString(R.string.navigate_up)), shortcuts.map { it.label })
    }
}
