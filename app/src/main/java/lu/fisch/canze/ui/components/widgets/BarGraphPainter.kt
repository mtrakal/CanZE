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
import lu.fisch.canze.widgets.BarGraph

/** The values as red marks on the grey graph scale, the title in the top left corner. */
internal fun DrawScope.drawBarGraph(graph: BarGraph, env: WidgetDrawEnv) {
    val x = graph.x
    val y = graph.y
    val width = graph.width
    strokeRect(Color.Black, x, y, width, graph.height)
    val graphWidth = PlotterGeometry.graphWidth(width, graph.min, graph.max, env.text, graph.majorTicks)
    val left = x + width - graphWidth
    val ticks = drawGraphTicks(graph, graphWidth, env)
    // the frame keeps the colour of the ticks
    strokeRect(if (ticks) env.palette.gray else Color.Black, left, y, graphWidth, graph.height)

    val values = graph.valuesSnapshot()
    if (values.isNotEmpty()) {
        val markWidth = BarGraphGeometry.markWidth(values.size, graphWidth)
        for (mark in BarGraphGeometry.marks(values, graphWidth, graph.height, graph.min, graph.max)) {
            fillRect(env.palette.red, left + mark.x, y + mark.y, markWidth, BarGraphGeometry.MARK_HEIGHT)
        }
    }
    drawGraphTitle(graph, graphWidth, env)
}

@PreviewAll
@Composable
private fun BarGraphPreview() = CanzePreview {
    val graph = BarGraph().apply {
        title = "Cell Voltages (V)"
        min = 3
        max = 5
        majorTicks = 1
        titleColor = CanzeTheme.colors.widgetForeground
        listOf(3.91, 3.93, 3.92, 3.95, 3.90, 3.94).forEachIndexed { i, v -> onFieldUpdateEvent(previewField(2, v, sid = "cell$i")) }
    }
    WidgetPreviewCanvas(graph, Modifier.fillMaxWidth().height(CanzeTheme.dimens.appBarHeight * 4))
}
