package lu.fisch.canze.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import lu.fisch.canze.ui.theme.CanzeTheme

/**
 * One `TextView` in a `TableRow` (see [ViewTable]).
 *
 * [weight] is the `layout_weight`; [zeroWidth] is `android:width="0dp"` (the cell adds nothing to
 * its column width, it only gets its weight share); [width] a fixed `layout_width`. [gravity] is
 * `android:gravity`, [style] the `textSize` (null: 14sp), [color] the `textColor` (null: the
 * secondary text colour, as a `TextView` without one), [background] the `android:background`,
 * [margin] the `layout_margin` (outside the background), [fillHeight] `layout_height="fill_parent"`
 * (the cell, and its background, fills the row height; otherwise it wraps its text).
 */
@Immutable
data class TableCell(
    val text: String,
    val weight: Float = 0f,
    val zeroWidth: Boolean = false,
    val width: Dp? = null,
    val gravity: Alignment = Alignment.TopStart,
    val style: TextStyle? = null,
    val color: Color? = null,
    val background: Color? = null,
    val margin: Dp? = null,
    val fillHeight: Boolean = false,
    val underline: Boolean = false,
)

/** A `TableRow`: its cells, its `layout_weight` (share of the free table height) and `layout_marginTop`. */
@Immutable
data class TableRowSpec(
    val cells: List<TableCell>,
    val weight: Float = 0f,
    val marginTop: Dp? = null,
)

/**
 * `TableLayout` of `TableRow`s of `TextView`s, measured as the View classes do:
 *
 * 1. every column is as wide as its widest cell (wrapped text width plus margins; 0 for
 *    [TableCell.zeroWidth], [TableCell.width] when fixed);
 * 2. [stretchAllColumns] (`android:stretchColumns="*"`) spreads the free width equally over the columns;
 * 3. each row is a horizontal `LinearLayout` over the full width: cells start at their column width
 *    and the rest of the row width (negative when the columns are too wide) goes to the cells by
 *    `layout_weight`;
 * 4. a row is as high as its highest cell; when the table has a bounded height and rows have a
 *    weight, the free height goes to them by weight (`TableRow layout_weight`).
 *
 * The table fills the available width.
 */
@Composable
fun ViewTable(rows: List<TableRowSpec>, modifier: Modifier = Modifier, stretchAllColumns: Boolean = false) {
    Layout(
        content = {
            for (row in rows) {
                for (cell in row.cells) {
                    TableCellContent(cell)
                }
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val tableWidth = constraints.maxWidth
        val columnCount = rows.maxOfOrNull { it.cells.size } ?: 0
        val cellMeasurables = ArrayList<List<Measurable>>(rows.size)
        var index = 0
        for (row in rows) {
            cellMeasurables += measurables.subList(index, index + row.cells.size)
            index += row.cells.size
        }

        // 1. column widths from the content
        val columnWidths = IntArray(columnCount)
        rows.forEachIndexed { r, row ->
            row.cells.forEachIndexed { c, cell ->
                val margins = 2 * (cell.margin?.roundToPx() ?: 0)
                val width = when {
                    cell.zeroWidth -> margins
                    cell.width != null -> cell.width.roundToPx() + margins
                    else -> cellMeasurables[r][c].maxIntrinsicWidth(Constraints.Infinity)
                }
                if (width > columnWidths[c]) columnWidths[c] = width
            }
        }

        // 2. stretchColumns="*"
        val totalColumns = columnWidths.sum()
        if (stretchAllColumns && columnCount > 0 && totalColumns < tableWidth) {
            val extra = (tableWidth - totalColumns) / columnCount
            for (c in 0 until columnCount) columnWidths[c] += extra
        }

        // 3. cell widths: the column width plus the weight share of the rest of the row
        val cellWidths = rows.map { row ->
            val widths = IntArray(row.cells.size) { columnWidths[it] }
            var remaining = tableWidth - widths.sum()
            var weightSum = row.cells.sumOf { it.weight.toDouble() }.toFloat()
            if (weightSum > 0f && remaining != 0) {
                row.cells.forEachIndexed { c, cell ->
                    if (cell.weight > 0f) {
                        val share = (cell.weight * remaining / weightSum).toInt()
                        remaining -= share
                        weightSum -= cell.weight
                        widths[c] = (widths[c] + share).coerceAtLeast(0)
                    }
                }
            }
            widths
        }

        // 4. row heights
        val rowMargins = rows.map { it.marginTop?.roundToPx() ?: 0 }
        val rowHeights = IntArray(rows.size) { r ->
            cellMeasurables[r].indices.maxOfOrNull { c -> cellMeasurables[r][c].maxIntrinsicHeight(cellWidths[r][c]) } ?: 0
        }
        val contentHeight = rowHeights.sum() + rowMargins.sum()
        var rowWeightSum = rows.sumOf { it.weight.toDouble() }.toFloat()
        val tableHeight = if (rowWeightSum > 0f && constraints.hasBoundedHeight) constraints.maxHeight else contentHeight
        var remainingHeight = tableHeight - contentHeight
        if (rowWeightSum > 0f && remainingHeight != 0) {
            rows.forEachIndexed { r, row ->
                if (row.weight > 0f) {
                    val share = (row.weight * remainingHeight / rowWeightSum).toInt()
                    remainingHeight -= share
                    rowWeightSum -= row.weight
                    rowHeights[r] = (rowHeights[r] + share).coerceAtLeast(0)
                }
            }
        }

        val placeables = rows.mapIndexed { r, row ->
            row.cells.mapIndexed { c, cell ->
                val width = cellWidths[r][c]
                val height = if (cell.fillHeight) rowHeights[r] else minOf(cellMeasurables[r][c].maxIntrinsicHeight(width), rowHeights[r])
                cellMeasurables[r][c].measure(Constraints.fixed(width, height))
            }
        }

        layout(tableWidth, constraints.constrainHeight(tableHeight)) {
            var y = 0
            placeables.forEachIndexed { r, cells ->
                y += rowMargins[r]
                var x = 0
                for (placeable in cells) {
                    placeable.place(x, y)
                    x += placeable.width
                }
                y += rowHeights[r]
            }
        }
    }
}

@Composable
private fun TableCellContent(cell: TableCell) {
    val colors = CanzeTheme.colors
    var modifier: Modifier = Modifier
    if (cell.margin != null) modifier = modifier.padding(cell.margin)
    if (cell.background != null) modifier = modifier.background(cell.background)
    val style = (cell.style ?: CanzeTheme.text.body).let {
        if (cell.underline) it.copy(textDecoration = TextDecoration.Underline) else it
    }
    val align = when (cell.gravity) {
        Alignment.TopCenter, Alignment.Center, Alignment.BottomCenter -> TextAlign.Center
        Alignment.TopEnd, Alignment.CenterEnd, Alignment.BottomEnd -> TextAlign.End
        else -> TextAlign.Start
    }
    Box(modifier, contentAlignment = cell.gravity) {
        ViewText(cell.text, style = style, color = cell.color ?: colors.textSecondary, textAlign = align)
    }
}
