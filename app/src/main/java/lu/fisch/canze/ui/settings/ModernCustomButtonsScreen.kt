package lu.fisch.canze.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The custom buttons in the modern style: the two lists as cards (the picked row on secondaryContainer) and tonal buttons between them. */
@Composable
fun ModernCustomButtonsScreen(state: CustomButtonsState, onIntent: (CustomButtonsIntent) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL),
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        Text("All activities", style = ModernTheme.type.cardTitle, color = scheme.primary)
        ChoiceCard(state.all, state.allPosition, { onIntent(CustomButtonsIntent.PickAll(it)) }, Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            listOf(
                "Add" to CustomButtonsIntent.Add,
                "Remove" to CustomButtonsIntent.Remove,
                "Up" to CustomButtonsIntent.Up,
                "Down" to CustomButtonsIntent.Down,
            ).forEach { (label, intent) ->
                FilledTonalButton({ onIntent(intent) }, Modifier.weight(1f), contentPadding = BUTTON_PADDING) { Text(label, maxLines = 1) }
            }
        }
        Text("Selected activities", style = ModernTheme.type.cardTitle, color = scheme.primary)
        ChoiceCard(state.selected, state.selectedHighlight, { onIntent(CustomButtonsIntent.PickSelected(it)) }, Modifier.weight(1f))
    }
}

@Composable
private fun ChoiceCard(items: List<String>, highlighted: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    LazyColumn(modifier.fillMaxWidth().clip(ModernShapeTokens.card).background(scheme.surfaceContainer)) {
        itemsIndexed(items) { index, title ->
            val picked = index == highlighted
            Text(
                title,
                Modifier
                    .fillMaxWidth()
                    .background(if (picked) scheme.secondaryContainer else scheme.surfaceContainer)
                    .clickable(role = Role.Button) { onPick(index) }
                    .padding(horizontal = ROW_H, vertical = ROW_V),
                style = ModernTheme.type.body,
                color = if (picked) scheme.onSecondaryContainer else scheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val ROW_H = 12.dp
private val ROW_V = 10.dp
private val BUTTON_PADDING = PaddingValues(horizontal = 8.dp)

@PreviewAll
@Composable
private fun ModernCustomButtonsScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernCustomButtonsScreen(
            CustomButtonsState(
                all = listOf("CONSUMPTION", "CHARGING", "BATTERY", "DRIVING", "CLIMATE"),
                selected = listOf("BATTERY", "DRIVING"),
                allPosition = 2,
                selectedHighlight = 1,
            ),
            onIntent = {},
        )
    }
}
