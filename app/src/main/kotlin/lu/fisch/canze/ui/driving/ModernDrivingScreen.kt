package lu.fisch.canze.ui.driving

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.StateFlow
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.driving.DrivingValues
import lu.fisch.canze.domain.driving.TripStart
import lu.fisch.canze.domain.driving.eco.EcoState
import lu.fisch.canze.domain.settings.UiStyle
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DebugLine
import lu.fisch.canze.ui.components.OverflowItem
import lu.fisch.canze.ui.components.OverflowMenu
import lu.fisch.canze.ui.components.rememberDebugText
import lu.fisch.canze.ui.modern.DynamicsBackground
import lu.fisch.canze.ui.modern.PowerGauge
import lu.fisch.canze.ui.modern.PowerLine
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * The modern driving screen, portrait (spec 3.2): the eco gauge, then three sections of cards with
 * all the values of the classic screen. Inside [ModernTheme]; the same [DrivingViewModel] as the classic one.
 */
@Composable
fun ModernDrivingRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    onOpenHud: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DrivingViewModel = viewModel {
        val container = CanZeApplication.container
        DrivingViewModel(container.observeDriving, container.settingsRepository, container.milesMode())
    },
    connectionState: StateFlow<ConnectionState> = CanZeApplication.container.connectionManager.state,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val eco by viewModel.eco.collectAsStateWithLifecycle()
    val mirrored by viewModel.hudMirror.collectAsStateWithLifecycle()
    val connection by connectionState.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    // turned to landscape: the HUD on the same state (the user turned the phone on purpose, so no orientation lock)
    if (showHud(UiStyle.MODERN)) {
        DrivingHudContent(
            state = state,
            eco = eco,
            mirrored = mirrored,
            onMirrorChange = { viewModel.onIntent(DrivingIntent.SetHudMirror(it)) },
            lockLandscape = false,
            onBack = onBack,
            onBluetoothClick = onBluetoothClick,
            modifier = modifier,
            connection = connection,
            onIntent = viewModel::onIntent,
        )
    } else {
        ConnectionScaffold(
            Screen.Driving.title,
            onBack,
            onBluetoothClick,
            modifier,
            actions = { ModernDrivingMenu(viewModel::onIntent, onOpenHud) },
            containerColor = scheme.surface,
            appBarColor = scheme.surface,
            onAppBarColor = scheme.onSurface,
        ) {
            ModernDrivingScreen(state, eco, viewModel::onIntent, rememberDebugText())
        }
    }
}

/** `menu_driving` plus the driving HUD: the overflow of the modern driving screen. */
@Composable
fun ModernDrivingMenu(onIntent: (DrivingIntent) -> Unit, onOpenHud: () -> Unit, modifier: Modifier = Modifier) {
    OverflowMenu(
        listOf(
            OverflowItem(stringResource(R.string.label_DistToDest)) { onIntent(DrivingIntent.SetDistanceToDestination) },
            OverflowItem(stringResource(R.string.label_TripConsumption)) { onIntent(DrivingIntent.ResetTripConsumption) },
            OverflowItem(stringResource(R.string.menu_driving_hud), onClick = onOpenHud),
        ),
        modifier,
    )
}

/**
 * The content of the modern driving screen. Without a font scale of 2 or more it fits the phone
 * height; the scroll container is the fallback for large text. The debug line stays at the bottom.
 */
@Composable
fun ModernDrivingScreen(state: DrivingState, eco: DrivingEco, onIntent: (DrivingIntent) -> Unit, debugText: String, modifier: Modifier = Modifier) {
    val sides = Modifier.padding(horizontal = ModernTheme.space.screenPadding)
    Column(modifier.fillMaxSize().padding(bottom = SCREEN_VERTICAL)) {
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .testTag(SCROLL_TAG),
        ) {
            // edge to edge, right under the app bar; the cards keep the screen padding
            GaugeHeader(state, eco)
            Column(sides) {
                SectionTitle(stringResource(R.string.driving_section_now))
                NowCards(state, onIntent)
                SectionTitle(stringResource(R.string.driving_section_pedal))
                PedalCards(state)
                SectionTitle(stringResource(R.string.driving_section_trip))
                TripCards(state, onIntent)
            }
        }
        DebugLine(debugText, sides)
    }
    if (state.distanceDialog) {
        DistanceDialog(onIntent)
    }
}

/**
 * The ring (instant power) with the speed, and the eco chip with the kW below it, all on the
 * [DynamicsBackground] coloured by the driving dynamics (smoothed power) instead of the eco disc.
 */
@Composable
private fun GaugeHeader(state: DrivingState, eco: DrivingEco) {
    DynamicsBackground(eco.dynamics, Modifier.fillMaxWidth()) {
        GaugeHeaderContent(state, eco)
    }
}

@Composable
private fun GaugeHeaderContent(state: DrivingState, eco: DrivingEco) {
    val type = ModernTheme.type
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = HEADER_TOP, bottom = HEADER_BOTTOM), horizontalAlignment = Alignment.CenterHorizontally) {
        PowerGauge(
            powerKw = eco.instantKw,
            eco = eco.state,
            ringRadius = RING_RADIUS,
            strokeWidth = RING_STROKE,
            showDisc = false,
            dotOutline = Color.Transparent,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    wholeSpeed(state),
                    style = type.displaySpeed.copy(fontSize = SPEED_SP.sp, lineHeight = SPEED_SP.sp),
                    color = scheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    stringResource(if (state.milesMode) R.string.unit_SpeedMi else R.string.unit_SpeedKm).trim(),
                    style = type.cardTitle,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        PowerLine(eco.instantKw, eco.state, state.ecoMode)
    }
}

/** The trip consumption value and its unit (the unit only with values); shared with the driving HUD. */
@Composable
@ReadOnlyComposable
internal fun tripConsumption(state: DrivingState): Pair<String, String> {
    val trip = state.trip
    val consumption = when (trip) {
        TripDisplay.NotYet -> stringResource(R.string.default_Zero)
        TripDisplay.Reset -> stringResource(R.string.default_Reset)
        TripDisplay.Waiting -> WAITING
        is TripDisplay.Values -> trip.consumption
    }
    val unit = if (trip is TripDisplay.Values) {
        stringResource(if (state.milesMode) R.string.unit_ConsumptionMiAlt else R.string.unit_ConsumptionKm)
    } else {
        ""
    }
    return consumption to unit
}

/** The speed as a whole number in the locale's digits; "-" without a value. */
internal fun wholeSpeed(state: DrivingState): String =
    state.speedValue?.takeIf { it.isFinite() }?.let { String.format(Locale.getDefault(), "%d", it.roundToInt()) } ?: DrivingState.DASH

/** Consumption and state of charge in a 2x2 grid with the destination; distances in the unit of the settings. */
@Composable
private fun NowCards(state: DrivingState, onIntent: (DrivingIntent) -> Unit) {
    val distanceUnit = stringResource(if (state.milesMode) R.string.unit_Mi else R.string.unit_Km)
    Column {
        CardRow {
            ValueCard(
                stringResource(R.string.label_InstantConsumption),
                state.consumption,
                stringResource(if (state.milesMode) R.string.unit_ConsumptionMiAlt else R.string.unit_ConsumptionKm),
                Modifier.weight(1f),
            )
            ValueCard(stringResource(R.string.label_UserSOC), state.stateOfCharge, unit = "", modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(CARD_GAP))
        CardRow {
            ValueCard(
                stringResource(R.string.label_DistToDest),
                state.distanceToDestination,
                distanceUnit,
                Modifier.weight(1f),
                onClick = { onIntent(DrivingIntent.SetDistanceToDestination) },
            )
            ValueCard(stringResource(R.string.label_DistAvailAtDest), state.distanceAvailableAtDestination, distanceUnit, Modifier.weight(1f))
        }
    }
}

/** The pedal position in percent, and the wheel torque: net in Nm with the braking and accelerating bars. */
@Composable
private fun PedalCards(state: DrivingState) {
    val percent = state.pedalProgress * PERCENT / DrivingState.PEDAL_MAX
    val net = state.accelTorqueProgress - state.brakeTorqueProgress
    Column {
        BarCard(stringResource(R.string.label_pedal), "$percent%") {
            PedalBar(state.pedalProgress, DrivingState.PEDAL_MAX)
        }
        Spacer(Modifier.height(CARD_GAP))
        BarCard(stringResource(R.string.label_wheel_torque), "$net ${stringResource(R.string.unit_Nm)}") {
            TorqueBars(state.brakeTorqueProgress, state.maxBrakeProgress, state.accelTorqueProgress)
        }
    }
}

/** Trip consumption (tap resets it), then trip distance and energy. */
@Composable
private fun TripCards(state: DrivingState, onIntent: (DrivingIntent) -> Unit) {
    val trip = state.trip
    val (consumption, consumptionUnit) = tripConsumption(state)
    Column {
        ValueCard(
            stringResource(R.string.label_TripConsumption),
            consumption,
            consumptionUnit,
            Modifier.fillMaxWidth(),
            onClick = { onIntent(DrivingIntent.ResetTripConsumption) },
        )
        Spacer(Modifier.height(CARD_GAP))
        CardRow {
            ValueCard(
                stringResource(R.string.label_TripDistance),
                tripText(trip) { it.distance },
                stringResource(if (state.milesMode) R.string.unit_Mi else R.string.unit_Km),
                Modifier.weight(1f),
            )
            // the label carries the unit (kWh)
            ValueCard(stringResource(R.string.label_TripEnergy), tripText(trip) { it.energy }, unit = "", modifier = Modifier.weight(1f))
        }
    }
}

/** A section heading above its cards. */
@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        Modifier.padding(top = SECTION_TOP, bottom = SECTION_BOTTOM),
        style = ModernTheme.type.label,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

private const val SCROLL_TAG = "drivingScroll"

/** The gauge: the ring of 86 dp radius and 16 dp stroke, with its height. */
private val RING_RADIUS = 86.dp
private val RING_STROKE = 16.dp

/** The space between the edge of the header background and the ring (top) or the eco chip (bottom). */
private val HEADER_TOP = 8.dp
private val HEADER_BOTTOM = 12.dp

/** The speed in the disc, sp. */
private const val SPEED_SP = 64

private val CARD_GAP = 8.dp
private val SECTION_TOP = 8.dp
private val SECTION_BOTTOM = 4.dp
private val SCREEN_VERTICAL = 12.dp
private const val PERCENT = 100

@PreviewAll
@Composable
private fun ModernDrivingScreenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        ModernDrivingScreen(
            state = DrivingViewModel.stateOf(
                DrivingValues(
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
                    ecoMode = 1.0,
                ),
                destinationOdometer = 12_060f,
                tripStart = TripStart(11_900f, 20f, 3f),
                milesMode = false,
            ),
            eco = DrivingEco(EcoState.ECO, smoothedKw = 11.0, instantKw = 12.0, dynamics = 1f),
            onIntent = {},
            debugText = "#Debug",
        )
    }
}

@PreviewAll
@Composable
private fun ModernDrivingMenuPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        val scheme = MaterialTheme.colorScheme
        ConnectionScaffold(
            "Driving info",
            ConnectionState.CONNECTED,
            onBack = {},
            onBluetoothClick = {},
            actions = { ModernDrivingMenu({}, {}) },
            containerColor = scheme.surface,
            appBarColor = scheme.surface,
            onAppBarColor = scheme.onSurface,
        ) {}
    }
}
