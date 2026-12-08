package lu.fisch.canze.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * An AppCompat `Spinner` in dropdown mode with `simple_list_item_1` items: the selected item
 * (16sp, 16dp padding, 48dp high) and the dropdown triangle at the end; a tap opens the list.
 *
 * Its natural width is that of the widest of up to 15 items around the selection, as
 * `Spinner.measureContentWidth` (layouts with weights, e.g. [WeightedRow], depend on it).
 */
@Composable
fun CanzeSpinner(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = CanzeTheme.colors
    val dimens = CanzeTheme.dimens
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled && items.isNotEmpty(), role = Role.DropdownList) { expanded = true }
                .defaultMinSize(minHeight = dimens.spinnerItemMinHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).padding(horizontal = dimens.spinnerItemPadding)) {
                // invisible: the widest item sets the width
                for (item in measuredItems(items, selectedIndex)) {
                    SpinnerItemText(item, Modifier.alpha(0f))
                }
                SpinnerItemText(items.getOrNull(selectedIndex).orEmpty())
            }
            Box(Modifier.width(dimens.spinnerCaretSpace), contentAlignment = Alignment.Center) {
                Caret()
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = colors.floating,
        ) {
            items.forEachIndexed { index, item ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = dimens.spinnerItemMinHeight)
                        .clickable(role = Role.Button) {
                            expanded = false
                            onSelect(index)
                        }
                        .padding(horizontal = dimens.spinnerItemPadding),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    SpinnerItemText(item)
                }
            }
        }
    }
}

@Composable
private fun SpinnerItemText(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, color = CanzeTheme.colors.onBackground, style = CanzeTheme.text.listItem, maxLines = 1)

/** The dropdown triangle (`abc_spinner_mtrl_am_alpha` / `ic_spinner_caret`). */
@Composable
private fun Caret() {
    val color = CanzeTheme.colors.spinnerCaret
    val dimens = CanzeTheme.dimens
    Canvas(Modifier.size(dimens.spinnerCaretWidth, dimens.spinnerCaretHeight)) {
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width / 2, size.height)
            close()
        }
        drawPath(path, color)
    }
}

/** The items `Spinner.measureContentWidth` measures: at most 15, the window around [selected]. */
internal fun measuredItems(items: List<String>, selected: Int): List<String> {
    if (items.isEmpty()) return emptyList()
    var start = selected.coerceIn(0, items.size - 1)
    val end = minOf(items.size, start + MAX_ITEMS_MEASURED)
    start = maxOf(0, start - (MAX_ITEMS_MEASURED - (end - start)))
    return items.subList(start, end)
}

private const val MAX_ITEMS_MEASURED = 15

@PreviewAll
@Composable
private fun CanzeSpinnerPreview() = CanzePreview {
    CanzeSpinner(listOf("AIRBAG", "TDB", "EVC"), selectedIndex = 0, onSelect = {})
}
