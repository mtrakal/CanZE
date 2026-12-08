package lu.fisch.canze.ui.modern

import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import lu.fisch.canze.R
import lu.fisch.canze.domain.driving.eco.EcoState
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** Pill with the eco state label, border and text in the eco colour of [eco]. */
@Composable
fun EcoChip(eco: EcoState, modifier: Modifier = Modifier) {
    val color = ModernTheme.eco.colorOf(eco, MaterialTheme.colorScheme.outline)
    Box(
        modifier
            .height(30.dp)
            .border(width = 1.dp, color = color, shape = RoundedPill)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(ecoStateLabelRes(eco)),
            color = color,
            style = ModernTheme.type.cardTitle,
        )
    }
}

/** The label resource of an eco state, shared by the chip and the gauge's content description. */
@StringRes
internal fun ecoStateLabelRes(eco: EcoState): Int = when (eco) {
    EcoState.NEUTRAL -> R.string.eco_state_neutral
    EcoState.REGEN -> R.string.eco_state_regen
    EcoState.ECO -> R.string.eco_state_eco
    EcoState.NORMAL -> R.string.eco_state_normal
    EcoState.HIGH -> R.string.eco_state_high
}

private val RoundedPill = RoundedCornerShape(percent = 50)

@PreviewAll
@Composable
private fun EcoChipEcoPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { EcoChip(EcoState.ECO) }
}

@PreviewAll
@Composable
private fun EcoChipRegenPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { EcoChip(EcoState.REGEN) }
}

@PreviewAll
@Composable
private fun EcoChipNormalPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { EcoChip(EcoState.NORMAL) }
}

@PreviewAll
@Composable
private fun EcoChipHighPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { EcoChip(EcoState.HIGH) }
}

@PreviewAll
@Composable
private fun EcoChipNeutralPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { EcoChip(EcoState.NEUTRAL) }
}
