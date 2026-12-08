package lu.fisch.canze.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * The grey info bar with an HTML text and links (`TextView` with `?attr/colorButtonNormal`
 * background, 10dp side and 5dp bottom padding, `LinkMovementMethod`). A tapped link goes to
 * [onLink] with its URL.
 */
@Composable
fun HtmlInfoBar(@StringRes html: Int, onLink: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = CanzeTheme.colors
    val spacing = CanzeTheme.spacing
    val linkStyle = TextLinkStyles(SpanStyle(color = colors.accent, textDecoration = TextDecoration.Underline))
    val source = stringResource(html)
    val text = remember(source, linkStyle) {
        AnnotatedString.fromHtml(source, linkStyle) { link -> (link as? LinkAnnotation.Url)?.let { onLink(it.url) } }
    }
    Text(
        text,
        modifier
            .background(colors.button)
            .padding(start = spacing.medium, end = spacing.medium, bottom = spacing.infoBarBottom),
        color = colors.textSecondary,
        style = CanzeTheme.text.body,
    )
}

/** The "Debug …" line at the bottom of the measurement screens (`label_debug` + `textDebug`). */
@Composable
fun DebugLine(text: String, modifier: Modifier = Modifier) {
    val style = CanzeTheme.text.body
    val color = CanzeTheme.colors.textSecondary
    Row(modifier) {
        Text(stringResource(R.string.label_debug), color = color, style = style)
        Text(text, color = color, style = style)
    }
}

/**
 * The debug text a screen shows while it is composed: the device's debug messages, as
 * `CanzeActivity.dropDebugMessage` / `appendDebugMessage`.
 */
@Composable
fun rememberDebugText(): String {
    var text by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        val listener = object : DebugListener {
            override fun dropDebugMessage(msg: String?) {
                text = msg
            }

            override fun appendDebugMessage(msg: String?) {
                text = text.orEmpty() + msg.orEmpty()
            }
        }
        CanZeApplication.container.debugConsole?.setDebugListener(listener)
        onDispose { CanZeApplication.container.debugConsole?.setDebugListener(null) }
    }
    return text ?: stringResource(R.string.default_debug)
}

@PreviewAll
@Composable
private fun HtmlInfoBarPreview() = CanzePreview {
    HtmlInfoBar(R.string.help_QA, onLink = {})
}

@PreviewAll
@Composable
private fun DebugLinePreview() = CanzePreview {
    DebugLine("7ec.623203.24 ... fail")
}
