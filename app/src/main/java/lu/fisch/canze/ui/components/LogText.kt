package lu.fisch.canze.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * A `ScrollView` with one `TextView` the screen appends to (the logs of the diagnostics screens):
 * plain text in the default style, scrolled by the user (appending does not scroll, as today).
 * Lines break as a `TextView` breaks them (high quality strategy).
 */
@Composable
fun LogText(text: String, modifier: Modifier = Modifier, style: TextStyle = CanzeTheme.text.body) {
    Column(modifier.verticalScroll(rememberScrollState())) {
        ViewText(text, Modifier.fillMaxWidth(), style = style.copy(lineBreak = TEXT_VIEW_LINE_BREAK))
    }
}

/** `TextView`'s default `breakStrategy` (high quality), no line break style, no hyphenation. */
private val TEXT_VIEW_LINE_BREAK = LineBreak(LineBreak.Strategy.HighQuality, LineBreak.Strictness.Default, LineBreak.WordBreak.Default)

@PreviewAll
@Composable
private fun LogTextPreview() = CanzePreview {
    LogText("\nSending initialisation sequence\nReceived expected result\n==========\n")
}
