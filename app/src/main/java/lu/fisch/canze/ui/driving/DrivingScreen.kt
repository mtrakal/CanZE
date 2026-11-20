package lu.fisch.canze.ui.driving

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.driving.DrivingValues
import lu.fisch.canze.domain.driving.TripStart
import lu.fisch.canze.ui.components.BarStyle
import lu.fisch.canze.ui.components.CanzeProgressBar
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.OverflowItem
import lu.fisch.canze.ui.components.OverflowMenu
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The driving screen (was `DrivingActivity`), with its menu: distance to destination, reset trip. */
@Composable
fun DrivingRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DrivingViewModel = viewModel {
        val container = CanZeApplication.container
        DrivingViewModel(container.observeDriving, container.settingsRepository, container.milesMode())
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ConnectionScaffold(
        Screen.Driving.title,
        onBack,
        onBluetoothClick,
        modifier,
        actions = { DrivingMenu(viewModel::onIntent) },
    ) {
        DrivingScreen(state, viewModel::onIntent, rememberDebugText())
    }
}

/** `menu_driving`: both items in the overflow. */
@Composable
fun DrivingMenu(onIntent: (DrivingIntent) -> Unit, modifier: Modifier = Modifier) {
    OverflowMenu(
        listOf(
            OverflowItem(stringResource(R.string.label_DistToDest)) { onIntent(DrivingIntent.SetDistanceToDestination) },
            OverflowItem(stringResource(R.string.label_TripConsumption)) { onIntent(DrivingIntent.ResetTripConsumption) },
        ),
        modifier,
    )
}

/**
 * `activity_driving.xml` 1:1: pedal, wheel torques, speed, consumption, the destination and trip
 * table, the debug line; the `alert_dist_to_dest` dialog while [DrivingState.distanceDialog].
 */
@Composable
fun DrivingScreen(state: DrivingState, onIntent: (DrivingIntent) -> Unit, debugText: String, modifier: Modifier = Modifier) {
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
            PedalAndTorques(state)
            SpeedAndConsumption(state)
            DestinationAndTrip(state, onIntent)
        }
        DebugLine(debugText)
    }
    if (state.distanceDialog) {
        DistanceDialog(onIntent)
    }
}

/** Pedal position, then the wheel torque: braking (with the "aim" bar under it) left, accelerating right. */
@Composable
private fun PedalAndTorques(state: DrivingState, modifier: Modifier = Modifier) {
    val spacing = CanzeTheme.spacing
    Column(modifier) {
        ViewText(stringResource(R.string.label_pedal))
        CanzeProgressBar(state.pedalProgress, DrivingState.PEDAL_MAX, BarStyle.CANZE)
        ViewText(stringResource(R.string.label_wheel_torque), Modifier.padding(top = spacing.medium))
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(BRAKE_WEIGHT)) {
                CanzeProgressBar(state.brakeTorqueProgress, DrivingState.BRAKE_MAX, BarStyle.DECEL)
                CanzeProgressBar(
                    state.maxBrakeProgress,
                    DrivingState.BRAKE_MAX,
                    BarStyle.DECEL_AIM,
                    Modifier.padding(top = spacing.tiny),
                    height = CanzeTheme.dimens.progressBarThinHeight - spacing.tiny,
                )
            }
            CanzeProgressBar(state.accelTorqueProgress, DrivingState.ACCEL_MAX, BarStyle.ACCEL, Modifier.weight(ACCEL_WEIGHT))
        }
    }
}

/** The big speed and the momentary consumption, each with its unit. */
@Composable
private fun SpeedAndConsumption(state: DrivingState, modifier: Modifier = Modifier) {
    val text = CanzeTheme.text
    Column(modifier) {
        ValueWithUnit(
            state.speed,
            text.display,
            stringResource(if (state.milesMode) R.string.unit_SpeedMi else R.string.unit_SpeedKm),
            text.value,
        )
        ValueWithUnit(
            state.consumption,
            text.valueHuge,
            stringResource(if (state.milesMode) R.string.unit_ConsumptionMiAlt else R.string.unit_ConsumptionKm),
            text.small,
        )
    }
}

/** The table: destination (tap: set it), trip consumption (tap: reset), trip distance and energy, state of charge. */
@Composable
private fun DestinationAndTrip(state: DrivingState, onIntent: (DrivingIntent) -> Unit, modifier: Modifier = Modifier) {
    val text = CanzeTheme.text
    val trip = state.trip
    Column(modifier) {
        TableRow(
            stringResource(R.string.label_DistToDest),
            state.distanceToDestination,
            text.value,
            onClick = { onIntent(DrivingIntent.SetDistanceToDestination) },
        )
        TableRow(stringResource(R.string.label_DistAvailAtDest), state.distanceAvailableAtDestination, text.value)
        TableRow(
            stringResource(R.string.label_TripConsumption),
            when (trip) {
                TripDisplay.NotYet -> stringResource(R.string.default_Zero)
                TripDisplay.Reset -> stringResource(R.string.default_Reset)
                TripDisplay.Waiting -> WAITING
                is TripDisplay.Values -> trip.consumption
            },
            text.value,
            onClick = { onIntent(DrivingIntent.ResetTripConsumption) },
        )
        TableRow(stringResource(R.string.label_TripDistance), tripText(trip) { it.distance }, text.body)
        TableRow(stringResource(R.string.label_TripEnergy), tripText(trip) { it.energy }, text.body)
        TableRow(stringResource(R.string.label_UserSOC), state.stateOfCharge, text.body)
    }
}

internal const val WAITING = "..."

/** `layout_weight` of the braking and accelerating bars. */
private const val BRAKE_WEIGHT = 1f
private const val ACCEL_WEIGHT = 2f

/** `layout_weight` of label and value in a table row. */
private const val LABEL_WEIGHT = 0.8f
private const val VALUE_WEIGHT = 0.2f

/** Trip distance / energy: "-" before the first value, "" after a reset, "..." while waiting. */
internal fun tripText(trip: TripDisplay, value: (TripDisplay.Values) -> String): String = when (trip) {
    TripDisplay.NotYet -> DrivingState.DASH
    TripDisplay.Reset -> ""
    TripDisplay.Waiting -> WAITING
    is TripDisplay.Values -> value(trip)
}

/** A big value (`textAppearanceLarge`: primary colour) with its unit on the same baseline, centred. */
@Composable
private fun ValueWithUnit(value: String, valueStyle: TextStyle, unit: String, unitStyle: TextStyle) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Text(value, Modifier.alignByBaseline(), color = CanzeTheme.colors.onBackground, style = valueStyle, textAlign = TextAlign.End)
        ViewText(unit, Modifier.alignByBaseline(), style = unitStyle)
    }
}

/** A `TableRow` with a label (weight 0.8, tappable when [onClick] is set) and a value at the end (weight 0.2). */
@Composable
private fun TableRow(label: String, value: String, style: TextStyle, onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth()) {
        val labelModifier = if (onClick != null) {
            Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
        } else {
            Modifier
        }
        ViewText(label, Modifier.weight(LABEL_WEIGHT).then(labelModifier), style = style)
        ViewText(value, Modifier.weight(VALUE_WEIGHT), style = style, textAlign = TextAlign.End)
    }
}

/** `alert_dist_to_dest`: a number field; OK adds the distance to the odometer, Double twice the distance. */
@Composable
internal fun DistanceDialog(onIntent: (DrivingIntent) -> Unit) {
    var distance by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = { onIntent(DrivingIntent.DismissDistanceDialog) },
        title = { Text(stringResource(R.string.prompt_Distance)) },
        text = {
            Column {
                Text(stringResource(R.string.prompt_SetDistance))
                TextField(
                    distance,
                    onValueChange = { distance = it },
                    Modifier
                        .fillMaxWidth()
                        .padding(top = CanzeTheme.spacing.setting)
                        .focusRequester(focus),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onIntent(DrivingIntent.DistanceEntered(distance, double = false)) }) {
                Text(stringResource(R.string.default_Ok))
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onIntent(DrivingIntent.DistanceEntered(distance, double = true)) }) {
                    Text(stringResource(R.string.button_Double))
                }
                TextButton(onClick = { onIntent(DrivingIntent.DismissDistanceDialog) }) {
                    Text(stringResource(R.string.default_Cancel))
                }
            }
        },
    )
    // the old dialog forced the keyboard open; the field is attached after the dialog's first frame
    LaunchedEffect(focus) {
        withFrameNanos { }
        focus.requestFocus()
    }
}

private val previewValues = DrivingValues(
    dcPowerOut = 12.0,
    pedal = 40.0,
    totalPositiveTorque = 700.0,
    totalNegativeTorque = 0.0,
    totalPotentialResistiveWheelsTorque = -600.0,
    realSpeed = 80.0,
    stateOfCharge = 64.5,
    rangeEstimate = 150.0,
    odometer = 12_000.0,
    tripMeterB = 120.0,
    tripEnergyB = 18.0,
)

@PreviewAll
@Composable
private fun DrivingScreenPreview() = CanzePreview {
    DrivingScreen(
        state = DrivingViewModel.stateOf(previewValues, destinationOdometer = 12_060f, tripStart = TripStart(11_900f, 20f, 3f), milesMode = false),
        onIntent = {},
        debugText = "#Debug",
    )
}

@PreviewAll
@Composable
private fun DrivingMenuPreview() = CanzePreview(showWholeScreen = true) {
    ConnectionScaffold("Driving info", ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}, actions = { DrivingMenu(onIntent = {}) }) {}
}
