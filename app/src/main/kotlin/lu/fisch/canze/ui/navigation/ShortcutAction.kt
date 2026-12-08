package lu.fisch.canze.ui.navigation

import android.content.Context
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo
import lu.fisch.canze.R

/** What a keyboard shortcut does (plan 4, AD.7). */
sealed interface ShortcutAction {
    /** Shows the page of [item] (the bar item). */
    data class Open(val item: TopLevel) : ShortcutAction

    /** As the back gesture. */
    data object Back : ShortcutAction
}

/**
 * The action of a key press: Ctrl+1 to Ctrl+5 the items of the bar in their order ([modern] style only,
 * the classic style has no bar), Alt+Left back; null for any other key.
 */
fun shortcutAction(keyCode: Int, ctrl: Boolean, alt: Boolean, shift: Boolean, modern: Boolean): ShortcutAction? {
    val page = keyCode - KeyEvent.KEYCODE_1
    return when {
        shift -> null
        ctrl && !alt && modern && page in TopLevel.entries.indices -> ShortcutAction.Open(TopLevel.entries[page])
        alt && !ctrl && keyCode == KeyEvent.KEYCODE_DPAD_LEFT -> ShortcutAction.Back
        else -> null
    }
}

/** The shortcuts of [shortcutAction] for the system Keyboard Shortcut Helper, labelled as on the bar. */
fun shortcutGroups(context: Context, modern: Boolean): List<KeyboardShortcutGroup> {
    val pages = if (modern) {
        TopLevel.entries.mapIndexed { index, item ->
            KeyboardShortcutInfo(context.getString(item.title), KeyEvent.KEYCODE_1 + index, KeyEvent.META_CTRL_ON)
        }
    } else {
        emptyList()
    }
    val back = KeyboardShortcutInfo(context.getString(R.string.navigate_up), KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.META_ALT_ON)
    return listOf(KeyboardShortcutGroup(context.getString(R.string.shortcut_group_navigation), pages + back))
}
