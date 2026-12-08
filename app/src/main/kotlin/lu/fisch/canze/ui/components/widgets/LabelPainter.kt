package lu.fisch.canze.ui.components.widgets

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import lu.fisch.canze.classes.trimControlChars
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.Label

/** A box with the value as big as it fits and the title in the top left corner. */
internal fun DrawScope.drawLabel(label: Label, env: WidgetDrawEnv) {
    val x = label.x
    val y = label.y
    val width = label.width
    val height = label.height
    fillRect(label.background, x, y, width, height)
    strokeRect(label.foreground, x, y, width, height)

    val text = label.valueText()?.trimControlChars()
    if (label.isShowValue && text != null) {
        val size = LabelGeometry.valueSize(text, width, height, env.text)
        val origin = LabelGeometry.valueOrigin(text, x, y, width, height, size, env.text)
        env.text.draw(this, text, origin.x.toFloat(), origin.y.toFloat(), size.toFloat(), label.foreground)
    }

    val title = label.title
    if (title.isNotEmpty()) {
        val origin = LabelGeometry.titleOrigin(title, x, y, env.text)
        env.text.draw(this, title, origin.x.toFloat(), origin.y.toFloat(), LabelGeometry.TITLE_SIZE, label.titleColor)
    }
}

@PreviewAll
@Composable
private fun LabelPreview() = CanzePreview {
    val label = Label().apply {
        title = "State of health (%)"
        foreground = CanzeTheme.colors.widgetForeground
        background = CanzeTheme.colors.widgetBackground
        titleColor = CanzeTheme.colors.widgetForeground
        onFieldUpdateEvent(previewField(decimals = 1, value = 96.4))
    }
    WidgetPreviewCanvas(label, Modifier.fillMaxWidth().height(CanzeTheme.dimens.appBarHeight * 2))
}
