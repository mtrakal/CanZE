package lu.fisch.canze.ui.components

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

/**
 * A [TextFieldState] for a text that lives in the caller (the screen state, changed through intents):
 * what is typed goes to [onValueChange], a [value] the caller changed replaces the text. The values the
 * field reported itself are not written back when they return, also not when they return late (typing
 * faster than the screen state follows), so the cursor stays where it is.
 */
@Composable
fun rememberHoistedTextFieldState(value: String, onValueChange: (String) -> Unit): TextFieldState {
    val state = rememberTextFieldState(value)
    val current by rememberUpdatedState(value)
    val report by rememberUpdatedState(onValueChange)
    val sync = remember { Sync(value) }
    SideEffect { sync.follow(value, state) }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            if (text != current) {
                sync.reported.addLast(text)
                report(text)
            }
        }
    }
    return state
}

/** The last [value][follow] of the caller and the texts reported to it that have not come back yet. */
private class Sync(private var value: String) {
    val reported = ArrayDeque<String>()

    fun follow(newValue: String, state: TextFieldState) {
        if (newValue == value) return
        value = newValue
        val echo = reported.indexOf(newValue)
        if (echo >= 0) {
            repeat(echo + 1) { reported.removeFirst() }
        } else {
            reported.clear()
            if (state.text.toString() != newValue) state.setTextAndPlaceCursorAtEnd(newValue)
        }
    }
}
