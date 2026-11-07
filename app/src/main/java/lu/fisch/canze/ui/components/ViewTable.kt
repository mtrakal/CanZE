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
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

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
data class TableRowSpec(val cells: List<TableCell>, val weight: Float = 0f, val marginTop: Dp? = null)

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
        TableMeasure(this, rows, measurables, stretchAllColumns).measure(constraints)
    }
}

/** The measuring of [ViewTable], step by step. */
private class TableMeasure(
    private val scope: MeasureScope,
    private val rows: List<TableRowSpec>,
    measurables: List<Measurable>,
    private val stretchAllColumns: Boolean,
) {
    private val cells: List<List<Measurable>> = rows.runningFold(0) { start, row -> start + row.cells.size }
        .zipWithNext { from, to -> measurables.subList(from, to) }

    fun measure(constraints: Constraints) = with(scope) {
        val tableWidth = constraints.maxWidth
        val cellWidths = rows.map { weighted(it.cells.map { cell -> cell.weight }, tableWidth, columnWidths(tableWidth)) }
        val rowHeights = rowHeights(cellWidths)
        val margins = rows.map { it.marginTop?.roundToPx() ?: 0 }
        val contentHeight = rowHeights.sum() + margins.sum()
        val hasRowWeights = rows.any { it.weight > 0f }
        val tableHeight = if (hasRowWeights && constraints.hasBoundedHeight) constraints.maxHeight else contentHeight
        val heights = weighted(rows.map { it.weight }, tableHeight - margins.sum(), rowHeights)
        val placeables = rows.mapIndexed { r, row ->
            row.cells.mapIndexed { c, cell ->
                val width = cellWidths[r][c]
                val height = if (cell.fillHeight) heights[r] else minOf(cells[r][c].maxIntrinsicHeight(width), heights[r])
                cells[r][c].measure(Constraints.fixed(width, height))
            }
        }
        layout(tableWidth, constraints.constrainHeight(tableHeight)) {
            var y = 0
            placeables.forEachIndexed { r, row ->
                y += margins[r]
                var x = 0
                for (placeable in row) {
                    placeable.place(x, y)
                    x += placeable.width
                }
                y += heights[r]
            }
        }
    }

    /** Steps 1 and 2: the widest cell of each column, stretched if asked. */
    private fun columnWidths(tableWidth: Int): List<Int> = with(scope) {
        val columnCount = rows.maxOfOrNull { it.cells.size } ?: 0
        val widths = IntArray(columnCount)
        rows.forEachIndexed { r, row ->
            row.cells.forEachIndexed { c, cell ->
                val margins = 2 * (cell.margin?.roundToPx() ?: 0)
                val width = when {
                    cell.zeroWidth -> margins
                    cell.width != null -> cell.width.roundToPx() + margins
                    else -> cells[r][c].maxIntrinsicWidth(Constraints.Infinity)
                }
                widths[c] = maxOf(widths[c], width)
            }
        }
        val total = widths.sum()
        if (stretchAllColumns && columnCount > 0 && total < tableWidth) {
            val extra = (tableWidth - total) / columnCount
            for (c in widths.indices) widths[c] += extra
        }
        widths.toList()
    }

    /** Step 4: the highest cell of each row at its width. */
    private fun rowHeights(cellWidths: List<List<Int>>): List<Int> = cells.mapIndexed { r, row ->
        row.indices.maxOfOrNull { c -> row[c].maxIntrinsicHeight(cellWidths[r][c]) } ?: 0
    }

    /**
     * `LinearLayout` weights: each item starts at its [sizes] entry, the rest of [total] (negative
     * when too small) goes to the items by [weights], rounded down item by item as Android does.
     */
    private fun weighted(weights: List<Float>, total: Int, sizes: List<Int>): List<Int> {
        val result = sizes.take(weights.size).toMutableList()
        var remaining = total - result.sum()
        var weightSum = weights.sum()
        if (weightSum <= 0f || remaining == 0) return result
        weights.forEachIndexed { i, weight ->
            if (weight > 0f) {
                val share = (weight * remaining / weightSum).toInt()
                remaining -= share
                weightSum -= weight
                result[i] = (result[i] + share).coerceAtLeast(0)
            }
        }
        return result
    }
}

/** `layout_weight` of the label and value columns of the label/value tables. */
const val LABEL_WEIGHT = 0.7f
const val VALUE_WEIGHT = 0.3f

/** The common label/value row: label 70 %, value 30 % right aligned (`layout_weight` 0.7 / 0.3, `width="0dp"`). */
fun labelValueRow(label: String, value: String, valueWeight: Float = VALUE_WEIGHT) = TableRowSpec(
    listOf(
        TableCell(label, weight = LABEL_WEIGHT, zeroWidth = true),
        TableCell(value, weight = valueWeight, zeroWidth = true, gravity = Alignment.TopEnd),
    ),
)

@Composable
private fun TableCellContent(cell: TableCell) {
    val style = (cell.style ?: CanzeTheme.text.body).let {
        if (cell.underline) it.copy(textDecoration = TextDecoration.Underline) else it
    }
    val align = when (cell.gravity) {
        Alignment.TopCenter, Alignment.Center, Alignment.BottomCenter -> TextAlign.Center
        Alignment.TopEnd, Alignment.CenterEnd, Alignment.BottomEnd -> TextAlign.End
        else -> TextAlign.Start
    }
    Box(
        Modifier
            .then(if (cell.margin != null) Modifier.padding(cell.margin) else Modifier)
            .then(if (cell.background != null) Modifier.background(cell.background) else Modifier),
        contentAlignment = cell.gravity,
    ) {
        ViewText(cell.text, style = style, color = cell.color ?: CanzeTheme.colors.textSecondary, textAlign = align)
    }
}

@PreviewAll
@Composable
private fun ViewTablePreview() = CanzePreview {
    ViewTable(
        listOf(
            TableRowSpec(listOf(TableCell("Plug Status", weight = 0.7f, zeroWidth = true), TableCell("Connected", weight = 0.3f, zeroWidth = true))),
            TableRowSpec(listOf(TableCell("Odometer", weight = 1f), TableCell("End", weight = 1f), TableCell("Type", weight = 1f))),
            TableRowSpec(
                listOf(
                    TableCell("3.912", background = CanzeTheme.colors.button, margin = CanzeTheme.spacing.tiny, gravity = Alignment.Center),
                    TableCell("3.915", background = CanzeTheme.colors.button, margin = CanzeTheme.spacing.tiny, underline = true),
                ),
            ),
        ),
        stretchAllColumns = false,
    )
}
