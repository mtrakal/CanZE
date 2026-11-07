package lu.fisch.canze.ui.tires

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.tires.TiresStatus
import lu.fisch.canze.domain.tires.Wheel
import lu.fisch.canze.ui.components.CanzeButton
import lu.fisch.canze.ui.components.CanzeTextField
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The tires screen (was `TiresActivity`). */
@Composable
fun TiresRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TiresViewModel = viewModel {
        val container = CanZeApplication.container
        TiresViewModel(container.observeTires, container.tpmsUseCase(), container.messages, container.io)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(Screen.Tires.title, onBack, onBluetoothClick, modifier) {
        TiresScreen(state, viewModel::onIntent, rememberTiresDebugText(state.status.lastUpdatedSid))
    }
}

/** The debug line shows the device's debug messages and the SID of each updated field, whichever came last. */
@Composable
private fun rememberTiresDebugText(lastUpdatedSid: String?): String {
    val debug = rememberDebugText()
    val merged = remember { MergedDebugText(debug) }
    return merged.next(debug, lastUpdatedSid)
}

/** Both sources write the same line: the one that changed last wins. */
private class MergedDebugText(private var shown: String) {
    private var lastDebug = shown
    private var lastSid: String? = null

    fun next(debug: String, sid: String?): String {
        if (debug != lastDebug) {
            lastDebug = debug
            shown = debug
        }
        if (sid != lastSid) {
            lastSid = sid
            if (sid != null) shown = sid
        }
        return shown
    }
}

/**
 * `activity_tires.xml` 1:1: front and rear wheels (label, state, pressure, sensor id), the
 * pressure note, the speed-pressure misadaption, the TPMS buttons, the debug line.
 */
@Composable
fun TiresScreen(state: TiresState, onIntent: (TiresIntent) -> Unit, debugText: String, modifier: Modifier = Modifier) {
    val spacing = CanzeTheme.spacing
    Column(
        modifier
            .fillMaxSize()
            .padding(spacing.screen),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            WheelPair(Wheel.FRONT_LEFT, Wheel.FRONT_RIGHT, FRONT_WEIGHTS, state, onIntent)
            Spacer(Modifier.height(spacing.block))
            ViewText(
                stringResource(R.string.help_PressuresMbar),
                Modifier
                    .padding(vertical = spacing.tiny)
                    .fillMaxWidth()
                    .background(CanzeTheme.colors.button)
                    .padding(start = spacing.medium, end = spacing.medium, bottom = spacing.infoBarBottom),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(spacing.block))
            WheelPair(Wheel.REAR_LEFT, Wheel.REAR_RIGHT, REAR_WEIGHTS, state, onIntent)
            ViewText(stringResource(R.string.default_DoubleSpace), Modifier.fillMaxWidth())
            MisadaptionRow(state.status.misadaption, Modifier.fillMaxWidth())
            TpmsButtons(state.tpmsEnabled, onIntent, Modifier.fillMaxWidth())
        }
        DebugLine(debugText)
    }
}

/** One `TableLayout` of two wheels; [weights] are the measured widths of its three columns. */
@Composable
private fun WheelPair(
    left: Wheel,
    right: Wheel,
    weights: Triple<Float, Float, Float>,
    state: TiresState,
    onIntent: (TiresIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth()) {
        WheelColumn(left, state, onIntent, Modifier.weight(weights.first))
        Spacer(Modifier.weight(weights.second))
        WheelColumn(right, state, onIntent, Modifier.weight(weights.third))
    }
}

/** Label, state (alarm background above state 1), pressure (48sp, "-" from 3499 mbar) and the sensor id field. */
@Composable
private fun WheelColumn(wheel: Wheel, state: TiresState, onIntent: (TiresIntent) -> Unit, modifier: Modifier = Modifier) {
    val colors = CanzeTheme.colors
    val dash = stringResource(R.string.default_Dash)
    val stateCode = state.status.states[wheel]
    val pressure = state.status.pressures[wheel]
    Column(modifier.background(colors.button)) {
        ViewText(stringResource(LABELS.getValue(wheel)), Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        ViewText(
            stateCode?.let { stringArrayResource(R.array.list_TireStatus).getOrNull(it) } ?: dash,
            Modifier
                .fillMaxWidth()
                .background(if (stateCode != null && stateCode > STATE_OK_MAX) colors.alarm else colors.button),
            textAlign = TextAlign.Center,
        )
        ViewText(
            if (pressure == null || pressure >= PRESSURE_UNAVAILABLE) dash else pressure.toString(),
            Modifier.fillMaxWidth(),
            style = CanzeTheme.text.valueHuge,
            textAlign = TextAlign.Center,
        )
        CanzeTextField(
            state.ids[wheel.ordinal],
            { onIntent(TiresIntent.EditId(wheel, it)) },
            Modifier.fillMaxWidth(),
            enabled = state.tpmsEnabled,
            textAlign = TextAlign.Center,
            allowedChars = HEX_DIGITS,
            maxLength = ID_LENGTH,
            capitalizeCharacters = true,
        )
    }
}

@Composable
private fun MisadaptionRow(misadaption: Int?, modifier: Modifier = Modifier) {
    val texts = listOf(stringResource(R.string.default_Ok), stringResource(R.string.default_NotOk))
    Row(modifier) {
        ViewText(stringResource(R.string.label_TireSpdPresMisadaption), Modifier.weight(MISADAPTION_LABEL_WEIGHT))
        ViewText(
            misadaption?.let { texts.getOrNull(it) } ?: stringResource(R.string.default_Dash),
            Modifier.weight(1f),
            textAlign = TextAlign.End,
        )
    }
}

/** Read / write, save / load the sets A and B, swap front and rear. */
@Composable
private fun TpmsButtons(enabled: Boolean, onIntent: (TiresIntent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        ButtonPair(R.string.button_Tires_read to TiresIntent.Read, R.string.button_Tires_write to TiresIntent.Write, enabled, onIntent)
        ButtonPair(R.string.button_TiresSaveToA to TiresIntent.Save("A"), R.string.button_TiresLoadFromA to TiresIntent.Load("A"), enabled, onIntent)
        Row(Modifier.fillMaxWidth()) {
            // a TableRow aligns its buttons by their first baseline; the layout's text has a stray "S" before the resource reference, so it shows literally
            CanzeButton(SAVE_B_TEXT, { onIntent(TiresIntent.Save("B")) }, Modifier.weight(BUTTON_WEIGHT).alignByBaseline(), enabled = enabled)
            Spacer(Modifier.weight(1f))
            CanzeButton(stringResource(R.string.button_TiresLoadFromB), {
                onIntent(TiresIntent.Load("B"))
            }, Modifier.weight(BUTTON_WEIGHT).alignByBaseline(), enabled = enabled)
        }
        CanzeButton(stringResource(R.string.button_TiresSwapFrontRear), { onIntent(TiresIntent.Swap) }, Modifier.fillMaxWidth(), enabled = enabled)
    }
}

/** A `TableRow` of two buttons (weight 5) with a gap (weight 1). */
@Composable
private fun ButtonPair(
    left: Pair<Int, TiresIntent>,
    right: Pair<Int, TiresIntent>,
    enabled: Boolean,
    onIntent: (TiresIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        CanzeButton(stringResource(left.first), { onIntent(left.second) }, Modifier.weight(BUTTON_WEIGHT), enabled = enabled)
        Spacer(Modifier.weight(1f))
        CanzeButton(stringResource(right.first), { onIntent(right.second) }, Modifier.weight(BUTTON_WEIGHT), enabled = enabled)
    }
}

private val LABELS = mapOf(
    Wheel.FRONT_LEFT to R.string.label_TireFL,
    Wheel.FRONT_RIGHT to R.string.label_TireFR,
    Wheel.REAR_LEFT to R.string.label_TireRL,
    Wheel.REAR_RIGHT to R.string.label_TireRR,
)

/**
 * Column widths of the two `TableLayout`s (px on the baseline: the table sizes its columns by their
 * content, then shares the rest 5 : 1 : 5).
 */
private val FRONT_WEIGHTS = Triple(455f, 113f, 470f)
private val REAR_WEIGHTS = Triple(460f, 113f, 465f)

private const val BUTTON_WEIGHT = 5f
private const val MISADAPTION_LABEL_WEIGHT = 2f

/** States 0 (OK) and 1 (no info) keep the normal background. */
private const val STATE_OK_MAX = 1

/** From this pressure on the sensor has no value. */
private const val PRESSURE_UNAVAILABLE = 3499

/** `android:digits` and `android:maxLength` of the sensor id fields. */
private const val HEX_DIGITS = "0123456789ABCDEF"
private const val ID_LENGTH = 6

private const val SAVE_B_TEXT = "S@string/button_TiresSaveToB"

@PreviewAll
@Composable
private fun TiresScreenPreview() = CanzePreview {
    TiresScreen(
        state = TiresState(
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
