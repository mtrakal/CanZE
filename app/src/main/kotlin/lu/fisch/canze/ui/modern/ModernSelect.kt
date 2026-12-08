package lu.fisch.canze.ui.modern

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** A Material dropdown: [label] over the [selected] option, the [options] in a menu; [onSelect] gets the tapped index. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModernSelect(label: String, options: List<String>, selected: Int?, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = selected?.let { options.getOrNull(it) }.orEmpty(),
            onValueChange = {},
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
        )
        ExposedDropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        expanded = false
                        onSelect(index)
                    },
                )
            }
        }
    }
}

/** A log in a card: monospace text that scrolls inside the card. */
@Composable
fun LogCard(text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text,
        modifier
            .clip(ModernShapeTokens.card)
            .background(scheme.surfaceContainer)
            .verticalScroll(rememberScrollState())
            .padding(LOG_PADDING),
        style = ModernTheme.type.label.copy(fontFamily = FontFamily.Monospace),
        color = scheme.onSurface,
    )
}

private val LOG_PADDING = 12.dp

@PreviewAll
@Composable
private fun ModernSelectPreview() = CanzePreview {
    ModernTheme {
        ModernSelect("ECU", listOf("EVC", "LBC", "TDB"), selected = 1, onSelect = {}, modifier = Modifier.padding(16.dp))
    }
}

@PreviewAll
@Composable
private fun LogCardPreview() = CanzePreview {
    ModernTheme {
        LogCard("Sending initialisation sequence\nReceived expected result\n==========\n", Modifier.fillMaxWidth().padding(16.dp))
    }
}
