package lu.fisch.canze.ui.theme.modern

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import lu.fisch.canze.domain.driving.eco.EcoState
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern tokens at a glance: roles, eco and data colours, type scale and radii. */
@Composable
internal fun ModernTokenSheet() {
    val scheme = MaterialTheme.colorScheme
    val eco = ModernTheme.eco
    val data = ModernTheme.data
    val type = ModernTheme.type
    Column(
        Modifier
            .background(scheme.surface)
            .padding(ModernSpacing.screenPadding)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(ModernSpacing.s),
    ) {
        Text("Roles", style = type.cardTitle, color = scheme.onSurface)
        Row(horizontalArrangement = Arrangement.spacedBy(ModernSpacing.xxs)) {
            listOf(scheme.primary, scheme.primaryContainer, scheme.secondary, scheme.tertiary, scheme.error)
                .forEach { Swatch(it, ModernShapeTokens.small) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(ModernSpacing.xxs)) {
            listOf(
                scheme.surfaceContainerLowest,
                scheme.surfaceContainerLow,
                scheme.surfaceContainer,
                scheme.surfaceContainerHigh,
                scheme.surfaceContainerHighest,
            ).forEach { Swatch(it, ModernShapeTokens.small) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(ModernSpacing.xxs)) {
            listOf(scheme.onSurface, scheme.onSurfaceVariant, scheme.outline, scheme.outlineVariant)
                .forEach { Swatch(it, ModernShapeTokens.small) }
        }

        Text("Eco", style = type.cardTitle, color = scheme.onSurface)
        Row(horizontalArrangement = Arrangement.spacedBy(ModernSpacing.xs)) {
            listOf(EcoState.REGEN, EcoState.ECO, EcoState.NORMAL, EcoState.HIGH).forEach { state ->
                Chip(state.name, eco.colorOf(state, scheme.outline), type.label, scheme.surface)
            }
        }

        Text("Data", style = type.cardTitle, color = scheme.onSurface)
        Row(horizontalArrangement = Arrangement.spacedBy(ModernSpacing.xs)) {
            listOf(data.energyIn, data.consumption, data.warning).forEach { Swatch(it, ModernShapeTokens.full) }
        }

        Text("Type", style = type.cardTitle, color = scheme.onSurface)
        Text("104 kW 88", style = type.displaySpeed, color = scheme.onSurface)
        Text("52 % 4.2 kWh", style = type.heroValue, color = scheme.onSurface)
        Text("24 km/h 12.5 kWh/100 km", style = type.valueChip, color = scheme.onSurface)
        Text("Body text, 16 sp", style = type.body, color = scheme.onSurface)
        Text("Label, 12 sp", style = type.label, color = scheme.onSurfaceVariant)

        Text("Radii", style = type.cardTitle, color = scheme.onSurface)
        Row(horizontalArrangement = Arrangement.spacedBy(ModernSpacing.xs)) {
            Swatch(scheme.primaryContainer, ModernShapeTokens.small)
            Swatch(scheme.primaryContainer, ModernShapeTokens.medium)
            Swatch(scheme.primaryContainer, ModernShapeTokens.chip)
            Swatch(scheme.primaryContainer, ModernShapeTokens.card)
            Swatch(scheme.primaryContainer, ModernShapeTokens.tile)
            Swatch(scheme.primaryContainer, ModernShapeTokens.hero)
            Swatch(scheme.primaryContainer, ModernShapeTokens.full)
        }
        Spacer(Modifier.height(ModernSpacing.xxs))
    }
}

@Composable
private fun Swatch(color: Color, shape: Shape) = Box(
    Modifier
        .size(ModernSpacing.xl)
        .background(color, shape)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
)

@Composable
private fun Chip(text: String, color: Color, style: TextStyle, textColor: Color) = Box(
    Modifier
        .height(ModernSpacing.xl)
        .background(color, ModernShapeTokens.full)
        .padding(horizontal = ModernSpacing.xs),
    contentAlignment = Alignment.Center,
) {
    Text(text, style = style, color = textColor)
}

@PreviewAll
@Composable
private fun ModernTokenSheetPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme { ModernTokenSheet() }
}
