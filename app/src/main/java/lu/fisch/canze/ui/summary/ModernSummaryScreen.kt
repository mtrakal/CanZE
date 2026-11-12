package lu.fisch.canze.ui.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.domain.summary.SummaryItem
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.modern.ValueTile
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern summary screen: the same [SummaryViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernSummaryRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SummaryViewModel = viewModel {
        SummaryViewModel(CanZeApplication.container.observeSummary, CanZeApplication.container.milesMode())
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.Summary.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernSummaryScreen(state, rememberDebugText())
    }
}

/**
 * The usable state of charge and the range in a hero card, every other row of the classic table as
 * a tile, two in a row and in the same order, and the debug line. Scrolls.
 */
@Composable
fun ModernSummaryScreen(state: SummaryState, debugText: String, modifier: Modifier = Modifier) {
    val hero = state.rows.filter { it.item in HERO_ITEMS }
    val tiles = state.rows.filterNot { it.item in HERO_ITEMS }
    Column(modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL)) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            if (hero.isNotEmpty()) HeroCard(hero)
            tiles.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                    pair.forEach { row ->
                        // the unit in the smaller unit style, so "14.8 kWh/100 km" fits
                        val (value, unit) = splitUnit(row.value)
                        ValueTile(stringResource(row.item.label), value, Modifier.weight(1f), unit = unit)
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        DebugLine(debugText)
    }
}

/** The hero rows side by side on primaryContainer: label over the large value. */
@Composable
private fun HeroCard(rows: List<SummaryRow>) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    Row(
        Modifier
            .fillMaxWidth()
            .clip(ModernShapeTokens.hero)
            .background(scheme.primaryContainer)
            .padding(HERO_PADDING),
        horizontalArrangement = Arrangement.spacedBy(GAP),
        verticalAlignment = Alignment.Bottom,
    ) {
        rows.forEach { row ->
            Column(Modifier.weight(1f)) {
                Text(stringResource(row.item.label), style = type.label, color = scheme.onPrimaryContainer, maxLines = 2)
                Text(row.value, style = type.valueLarge, color = scheme.onPrimaryContainer, maxLines = 1)
            }
        }
    }
}

/** "152.0 km" → "152.0" and " km"; a value without a unit stays whole. */
internal fun splitUnit(text: String): Pair<String, String> {
    val space = text.indexOf(' ')
    return if (space < 0) text to "" else text.substring(0, space) to text.substring(space)
}

/** The values of the hero card, left to right. */
private val HERO_ITEMS = listOf(SummaryItem.USER_SOC, SummaryItem.RANGE)
private val GAP = 8.dp
private val SCREEN_VERTICAL = 12.dp
private val HERO_PADDING = 20.dp

@PreviewAll
@Composable
private fun ModernSummaryScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernSummaryScreen(
            SummaryState(
                listOf(
                    SummaryRow(SummaryItem.USER_SOC, "64.5"),
                    SummaryRow(SummaryItem.RANGE, "152.0 km"),
                    SummaryRow(SummaryItem.STATE_OF_HEALTH, "93.0"),
                    SummaryRow(SummaryItem.SPEED),
                    SummaryRow(SummaryItem.TRIP_CONSUMPTION, "14.8 kWh/100 km"),
                ),
            ),
            debugText = "#Debug",
        )
    }
}
