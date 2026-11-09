package lu.fisch.canze.ui.components.widgets

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.Kompass

/** A dial symmetric around 0 in fixed colours (white, dark grey), needle, value and title. */
internal fun DrawScope.drawKompass(kompass: Kompass, env: WidgetDrawEnv) {
    val x = kompass.x
    val y = kompass.y
    val width = kompass.width
    val height = kompass.height
    val palette = env.palette
    fillRect(Color.White, 0, 0, width, height)
    val dial = DialGeometry(kompass.angle, kompass.padding, x, y, width, height)
    strokeRect(Color.Black, x, y, width, height)

    dial.arc().forEach { line(palette.grayDark, it) }
    drawKompassTicks(kompass, dial, env)
    val value = if (kompass.isInverted) -kompass.value else kompass.value
    fillPolygon(palette.red, dial.needle(dial.needleRotation(value, kompass.min, kompass.max)))

    val text = kompass.valueText()
    if (kompass.isShowValue && text != null) {
        drawDialValue(text, dial, env, KompassGeometry.valueSize(width), Color.White, palette.greenDark)
    }

    val title = kompass.title
    if (title.isNotEmpty()) {
        val tx = x + width / 2 - env.text.width(title, KompassGeometry.TITLE_SIZE) / 2
        env.text.draw(this, title, tx.toFloat(), (y + height - TITLE_BOTTOM).toFloat(), KompassGeometry.TITLE_SIZE, kompass.titleColor)
    }
}

/** From the middle (0) to the left with negative labels, then to the right with positive ones. */
private fun DrawScope.drawKompassTicks(kompass: Kompass, dial: DialGeometry, env: WidgetDrawEnv) {
    val minorTicks = kompass.minorTicks
    val majorTicks = kompass.majorTicks
    if (minorTicks <= 0 && majorTicks <= 0) return
    val color = env.palette.grayDark
    val (left, right) = KompassGeometry.ticks(dial, minorTicks, majorTicks, kompass.max - kompass.min)
    drawDialTicks(kompass, dial, env, color, left, labelStep = -majorTicks, firstLabel = 0)
    drawDialTicks(kompass, dial, env, color, right, labelStep = majorTicks, firstLabel = 0)
}

@PreviewAll
@Composable
private fun KompassPreview() = CanzePreview {
    val kompass = Kompass().apply {
        title = "Balance"
        max = 30
        majorTicks = 10
        minorTicks = 5
        onFieldUpdateEvent(previewField(decimals = 0, value = -12.0))
    }
    WidgetPreviewCanvas(kompass, Modifier.fillMaxWidth().height(CanzeTheme.dimens.appBarHeight * 5))
}
