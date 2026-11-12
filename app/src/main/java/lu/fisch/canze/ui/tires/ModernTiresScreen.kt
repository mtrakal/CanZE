package lu.fisch.canze.ui.tires

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.tires.TiresStatus
import lu.fisch.canze.domain.tires.Wheel
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.modern.ValueTile
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The modern tires screen: the same [TiresViewModel] as the classic one, inside [ModernTheme]. */
@Composable
fun ModernTiresRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TiresViewModel = viewModel {
        val container = CanZeApplication.container
        TiresViewModel(container.observeTires, container.tpmsUseCase(), container.messages, container.io)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    ConnectionScaffold(
        Screen.Tires.title,
        onBack,
        onBluetoothClick,
        modifier,
        containerColor = scheme.surface,
        appBarColor = scheme.surface,
        onAppBarColor = scheme.onSurface,
    ) {
        ModernTiresScreen(state, viewModel::onIntent, rememberTiresDebugText(state.status.lastUpdatedSid))
    }
}

/**
 * The four wheels as cards in their place (front on top): pressure, state (errorContainer above
 * state 1) and the sensor id; the pressure note, the speed-pressure misadaption, the TPMS buttons
 * and the debug line.
 */
@Composable
fun ModernTiresScreen(state: TiresState, onIntent: (TiresIntent) -> Unit, debugText: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().padding(horizontal = ModernTheme.space.screenPadding, vertical = SCREEN_VERTICAL)) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(GAP),
        ) {
            WheelRow(Wheel.FRONT_LEFT, Wheel.FRONT_RIGHT, state, onIntent)
            WheelRow(Wheel.REAR_LEFT, Wheel.REAR_RIGHT, state, onIntent)
            Text(stringResource(R.string.help_PressuresMbar), style = ModernTheme.type.label, color = scheme.onSurfaceVariant)
            val misadaption = state.status.misadaption
            ValueTile(
                stringResource(R.string.label_TireSpdPresMisadaption),
                misadaptionText(misadaption),
                Modifier.fillMaxWidth(),
                alarm = misadaption == MISADAPTION_NOT_OK,
            )
            TpmsButtons(state.tpmsEnabled, onIntent)
        }
        DebugLine(debugText)
    }
}

@Composable
private fun WheelRow(left: Wheel, right: Wheel, state: TiresState, onIntent: (TiresIntent) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
        WheelCard(left, state, onIntent, Modifier.weight(1f))
        WheelCard(right, state, onIntent, Modifier.weight(1f))
    }
}

/** One wheel: label, pressure in mbar ("-" from 3499 mbar), state and the editable sensor id. */
@Composable
private fun WheelCard(wheel: Wheel, state: TiresState, onIntent: (TiresIntent) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val type = ModernTheme.type
    val dash = stringResource(R.string.default_Dash)
    val stateCode = state.status.states[wheel]
    val pressure = state.status.pressures[wheel]?.takeIf { it < PRESSURE_UNAVAILABLE }
    val alarm = stateCode != null && stateCode > STATE_OK_MAX
    val content = if (alarm) scheme.onErrorContainer else scheme.onSurface
    Column(
        modifier
            .clip(ModernShapeTokens.card)
            .background(if (alarm) scheme.errorContainer else scheme.surfaceContainer)
            .padding(CARD_PADDING)
            .testTag(WHEEL_TAG),
    ) {
        Text(stringResource(LABELS.getValue(wheel)), style = type.label, color = if (alarm) content else scheme.onSurfaceVariant, maxLines = 1)
        Row {
            Text(pressure?.toString() ?: dash, Modifier.alignByBaseline(), style = type.valueKw, color = content, maxLines = 1)
            if (pressure != null) {
                Text(MBAR, Modifier.alignByBaseline().padding(start = UNIT_GAP), style = type.cardTitle, color = content, maxLines = 1)
            }
        }
        Text(
            stateCode?.let { stringArrayResource(R.array.list_TireStatus).getOrNull(it) } ?: dash,
            style = type.cardTitle,
            color = content,
            maxLines = 1,
        )
        OutlinedTextField(
            value = state.ids[wheel.ordinal],
            onValueChange = { typed -> onIntent(TiresIntent.EditId(wheel, typed.uppercase().filter { it in HEX_DIGITS }.take(ID_LENGTH))) },
            modifier = Modifier.fillMaxWidth().padding(top = GAP),
            enabled = state.tpmsEnabled,
            singleLine = true,
            textStyle = type.body.copy(textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
        )
    }
}

@Composable
@ReadOnlyComposable
private fun misadaptionText(misadaption: Int?): String {
    val texts = listOf(stringResource(R.string.default_Ok), stringResource(R.string.default_NotOk))
    return misadaption?.let { texts.getOrNull(it) } ?: stringResource(R.string.default_Dash)
}

/** Read / write, save / load the sets A and B, swap front and rear: tonal buttons in pairs. */
@Composable
private fun TpmsButtons(enabled: Boolean, onIntent: (TiresIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
        ButtonPair(R.string.button_Tires_read to TiresIntent.Read, R.string.button_Tires_write to TiresIntent.Write, enabled, onIntent)
        ButtonPair(R.string.button_TiresSaveToA to TiresIntent.Save("A"), R.string.button_TiresLoadFromA to TiresIntent.Load("A"), enabled, onIntent)
        ButtonPair(R.string.button_TiresSaveToB to TiresIntent.Save("B"), R.string.button_TiresLoadFromB to TiresIntent.Load("B"), enabled, onIntent)
        TpmsButton(R.string.button_TiresSwapFrontRear, TiresIntent.Swap, enabled, onIntent, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ButtonPair(left: Pair<Int, TiresIntent>, right: Pair<Int, TiresIntent>, enabled: Boolean, onIntent: (TiresIntent) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
        TpmsButton(left.first, left.second, enabled, onIntent, Modifier.weight(1f))
        TpmsButton(right.first, right.second, enabled, onIntent, Modifier.weight(1f))
    }
}

@Composable
private fun TpmsButton(label: Int, intent: TiresIntent, enabled: Boolean, onIntent: (TiresIntent) -> Unit, modifier: Modifier = Modifier) {
    FilledTonalButton({ onIntent(intent) }, modifier, enabled = enabled) {
        Text(stringResource(label), maxLines = 1)
    }
}

private val LABELS = mapOf(
    Wheel.FRONT_LEFT to R.string.label_TireFL,
    Wheel.FRONT_RIGHT to R.string.label_TireFR,
    Wheel.REAR_LEFT to R.string.label_TireRL,
    Wheel.REAR_RIGHT to R.string.label_TireRR,
)

internal const val WHEEL_TAG = "modernTiresWheel"

/** States 0 (OK) and 1 (no info) are no alarm; misadaption 1 is "not OK". */
private const val STATE_OK_MAX = 1
private const val MISADAPTION_NOT_OK = 1

/** From this pressure on the sensor has no value. */
private const val PRESSURE_UNAVAILABLE = 3499
private const val MBAR = "mbar"
private const val HEX_DIGITS = "0123456789ABCDEF"
private const val ID_LENGTH = 6
private val GAP = 8.dp
private val UNIT_GAP = 4.dp
private val SCREEN_VERTICAL = 12.dp
private val CARD_PADDING = 12.dp

@PreviewAll
@Composable
private fun ModernTiresScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernTiresScreen(
            TiresState(
                status = TiresStatus(
                    tpmsState = 1,
                    misadaption = 0,
                    states = mapOf(Wheel.FRONT_LEFT to 0, Wheel.FRONT_RIGHT to 0, Wheel.REAR_LEFT to 6, Wheel.REAR_RIGHT to 0),
                    pressures = mapOf(Wheel.FRONT_LEFT to 2500, Wheel.FRONT_RIGHT to 2480, Wheel.REAR_LEFT to 1900, Wheel.REAR_RIGHT to 3499),
                ),
                ids = listOf("8A1B2C", "8A1B2D", "8A1B2E", "8A1B2F"),
                tpmsEnabled = true,
            ),
            onIntent = {},
            debugText = "673.40",
        )
    }
}
