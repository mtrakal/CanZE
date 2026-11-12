package lu.fisch.canze.ui.prediction

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.prediction.ChargingPredictor
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.DataColors
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern charging prediction: the same [PredictionViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernPredictionRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PredictionViewModel = viewModel {
        val container = CanZeApplication.container
        PredictionViewModel(container.observePrediction, ChargingPredictor(container.currentCar()))
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.Prediction.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernPredictionScreen(state, rememberDebugText())
    }
}

/**
 * The state at this moment (state of charge, AC power, battery temperature) in a hero card, the
 * prediction table in a card with a state of charge bar per row, and the debug line.
 */
@Composable
fun ModernPredictionScreen(state: PredictionState, debugText: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL)) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            NowCard(state)
            PredictionCard(state.rows)
        }
        DebugLine(debugText)
    }
}

@Composable
private fun NowCard(state: PredictionState) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ModernShapeTokens.hero)
            .background(scheme.primaryContainer)
            .padding(HERO_PADDING),
    ) {
        Text(stringResource(R.string.label_StateAtThisMoment), style = type.label, color = scheme.onPrimaryContainer)
        Text(state.stateOfCharge, style = type.heroValue, color = scheme.onPrimaryContainer, maxLines = 1)
        Spacer(Modifier.height(GAP))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            NowValue(stringResource(R.string.label_ACPower), state.acPower, Modifier.weight(1f))
            NowValue(stringResource(R.string.label_BatteryTemperature), state.batteryTemperature, Modifier.weight(1f))
        }
    }
}

@Composable
private fun NowValue(label: String, value: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier) {
        Text(label, style = ModernTheme.type.label, color = scheme.onPrimaryContainer, maxLines = 1)
        Text(value, style = ModernTheme.type.valueChipCompact, color = scheme.onPrimaryContainer, maxLines = 1)
    }
}

/** "Charging prediction": the header and a line per 10 ticks, the state of charge also as a bar. */
@Composable
private fun PredictionCard(rows: List<PredictionTableRow>) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ModernShapeTokens.card)
            .background(scheme.surfaceContainer)
            .padding(CARD_PADDING),
        verticalArrangement = Arrangement.spacedBy(ROW_GAP),
    ) {
        Text(stringResource(R.string.label_ChargingPrediction), style = type.cardTitle, color = scheme.onSurface)
        TableLine(
            stringResource(R.string.label_Duration),
            stringResource(R.string.label_Soc),
            stringResource(R.string.label_Range),
            stringResource(R.string.label_DcPower),
            type.label.copy(color = scheme.onSurfaceVariant),
        )
        rows.forEach { row ->
            Column {
                TableLine(row.time, row.stateOfCharge, row.range, row.dcPower, type.body.copy(color = scheme.onSurface))
                SocBar(row.stateOfCharge.toFloatOrNull())
            }
        }
    }
}

/** Four cells (weights 0.3, 0.2, 0.2, 0.2 as the classic table), the numbers at the end. */
@Composable
private fun TableLine(time: String, stateOfCharge: String, range: String, dcPower: String, style: TextStyle) {
    Row(Modifier.fillMaxWidth()) {
        Text(time, Modifier.weight(TIME_WEIGHT), style = style, maxLines = 1)
        Text(stateOfCharge, Modifier.weight(VALUE_WEIGHT), style = style, textAlign = TextAlign.End, maxLines = 1)
        Text(range, Modifier.weight(VALUE_WEIGHT), style = style, textAlign = TextAlign.End, maxLines = 1)
        Text(dcPower, Modifier.weight(VALUE_WEIGHT), style = style, textAlign = TextAlign.End, maxLines = 1)
    }
}

/** A thin bar of the predicted state of charge; an empty track without a number. */
@Composable
private fun SocBar(percent: Float?) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = ROW_GAP)
            .height(BAR_HEIGHT)
            .clip(ModernShapeTokens.full)
            .background(MaterialTheme.colorScheme.outlineVariant),
    ) {
        val fraction = (percent ?: 0f).coerceIn(0f, PERCENT) / PERCENT
        if (fraction > 0f) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(ModernShapeTokens.full).background(DataColors.energyIn))
        }
    }
}

private const val TIME_WEIGHT = 0.3f
private const val VALUE_WEIGHT = 0.2f
private const val PERCENT = 100f
private val GAP = 8.dp
private val ROW_GAP = 4.dp
private val BAR_HEIGHT = 4.dp
private val SCREEN_VERTICAL = 12.dp
private val HERO_PADDING = 20.dp
private val CARD_PADDING = 12.dp

@PreviewAll
@Composable
private fun ModernPredictionScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernPredictionScreen(
            PredictionState(
                rows = List(PredictionState.ROWS) {
                    PredictionTableRow(PredictionViewModel.formatTime((it + 1) * 1_800), "${50 + 5 * it}", "${150 + 15 * it}", "21.5")
                },
                batteryTemperature = "18°C",
                acPower = "22 kW",
                stateOfCharge = "45%",
            ),
            debugText = "#Debug",
        )
    }
}
