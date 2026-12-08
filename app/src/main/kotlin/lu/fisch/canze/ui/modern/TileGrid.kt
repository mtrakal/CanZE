package lu.fisch.canze.ui.modern

import androidx.compose.foundation.layout.ExperimentalGridApi
import androidx.compose.foundation.layout.Grid
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * The number of columns of tiles at least [minTile] wide that fit [width] with [gap] between them:
 * between 1 and [maxColumns].
 */
fun tileColumns(width: Dp, minTile: Dp, maxColumns: Int, gap: Dp = TILE_GAP): Int =
    ((width + gap) / (minTile + gap)).toInt().coerceIn(1, maxColumns)

/**
 * Tiles in rows of equal columns (plan 4, AD.4): two on a phone, more on a wider window, as many as
 * fit at least [minTile] wide, at most [maxColumns]. A row is as high as its highest tile. The
 * experimental `Grid` stays in here, callers need no opt-in.
 */
@OptIn(ExperimentalGridApi::class)
@Composable
fun TileGrid(
    modifier: Modifier = Modifier,
    minTile: Dp = MIN_TILE,
    maxColumns: Int = MAX_COLUMNS,
    gap: Dp = TILE_GAP,
    content: @Composable () -> Unit,
) {
    Grid(
        config = {
            val columns = tileColumns(constraints.maxWidth.toDp(), minTile, maxColumns, gap)
            // equal columns: a plain 1.fr grows with a long label
            repeat(columns) { column(minmax(0.dp, 1.fr)) }
            gap(gap)
        },
        modifier = modifier.fillMaxWidth(),
    ) { content() }
}

/** Below this width a tile would not show its value on one line. */
val MIN_TILE = 140.dp
private const val MAX_COLUMNS = 4
private val TILE_GAP = 8.dp

@PreviewAll
@Composable
private fun TileGridPreview() = CanzePreview {
    ModernTheme {
        TileGrid(Modifier.padding(16.dp)) {
            listOf("Available range" to "168", "SOH" to "96", "12 V" to "14.1", "Odometer" to "42 180", "Speed" to "-").forEach { (label, value) ->
                ValueTile(label, value)
            }
        }
    }
}
