package lu.fisch.canze.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * A `TableRow` of the value tables: the label `TextView` (`layout_weight="0.7"`) and the value
 * at the end (`0.3`, `gravity="end"`), both 14sp in the secondary text colour. The weights are
 * [LABEL_WEIGHT] / [VALUE_WEIGHT] of [ViewTable]'s `labelValueRow`.
 */
@Composable
fun LabelValueRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = CanzeTheme.dimens.tableRowHeight),
    ) {
        ViewText(label, Modifier.weight(LABEL_WEIGHT))
        ViewText(value, Modifier.weight(VALUE_WEIGHT), textAlign = TextAlign.End)
    }
}

@PreviewAll
@Composable
private fun LabelValueRowPreview() = CanzePreview {
    LabelValueRow(label = "12 volt voltage (V)", value = "12.6")
}
