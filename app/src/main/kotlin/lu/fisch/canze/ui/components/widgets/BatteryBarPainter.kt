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
import lu.fisch.canze.widgets.BatteryBar

/** A bar coloured by the temperature, from the bottom (from the top when inverted), the value in dark green. */
internal fun DrawScope.drawBatteryBar(bar: BatteryBar, env: WidgetDrawEnv) {
    val x = bar.x
    val y = bar.y
    val width = bar.width
    val height = bar.height
    strokeRect(Color.Black, x, y, width, height)
    val fillHeight = BatteryBarGeometry.fillHeight(bar.value, bar.min, bar.max, height)
    val barWidth = BarGeometry.barWidth(width, bar.min, bar.max, bar.title, env.text, bar.majorTicks)
    strokeRect(Color.Black, x + width - barWidth, y, barWidth, height)
    val top = if (bar.isInverted) y + 1 else y + height - fillHeight
    fillRect(BatteryBarGeometry.color(bar.value, env.palette), x + 1 + width - barWidth, top, barWidth - 1, fillHeight)
    drawBarTicks(bar, barWidth, env)

    if (bar.isShowValue) {
        drawBarValue(bar.valueText().orEmpty(), bar, barWidth, env, env.palette.greenDark, centred = false)
    }
    drawBarTitle(bar, env, below = BATTERY_TITLE_BELOW)
}

/** The title of a [BatteryBar] sits 2 px higher than its height. */
private const val BATTERY_TITLE_BELOW = -2

@PreviewAll
@Composable
private fun BatteryBarPreview() = CanzePreview {
    val bar = BatteryBar().apply {
        title = "Battery temperature (°C)"
        min = -20
        max = 40
        majorTicks = 10
        minorTicks = 5
        titleColor = CanzeTheme.colors.widgetForeground
        onFieldUpdateEvent(previewField(decimals = 0, value = 21.0))
    }
    WidgetPreviewCanvas(bar, Modifier.fillMaxWidth().height(CanzeTheme.dimens.appBarHeight * 5))
}
