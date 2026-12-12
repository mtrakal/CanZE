package lu.fisch.canze.ui.driving

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.driving.DrivingValues
import lu.fisch.canze.domain.driving.TripStart
import lu.fisch.canze.domain.driving.eco.EcoState
import lu.fisch.canze.ui.components.BarStyle
import lu.fisch.canze.ui.components.BluetoothStateIcon
import lu.fisch.canze.ui.components.CanzeProgressBar
import lu.fisch.canze.ui.components.IconTooltip
import lu.fisch.canze.ui.modern.PowerGauge
import lu.fisch.canze.ui.modern.PowerLine
import lu.fisch.canze.ui.theme.modern.HudMirrorColors
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.modern.hudMirrorColorScheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * The landscape driving HUD (spec 3.1): a glance view with the power gauge as hero (speed in the
 * disc, eco chip and instantaneous kW below), and three values on each side. The layout is laid
 * out for [DESIGN_WIDTH] x [DESIGN_HEIGHT] dp and shrinks as a whole in a smaller window.
 *
 * [mirrored] is the windshield mirror: the content is flipped horizontally on black and only shows
 * the speed, the gauge, the usable state of charge and the range. The toggle is never flipped.
 * Tapping the toggle calls [onMirrorChange] with the new value; the caller remembers it.
 */
@Composable
fun DrivingHudScreen(
    state: DrivingState,
    eco: DrivingEco,
    mirrored: Boolean,
    onMirrorChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    connection: ConnectionState = ConnectionState.CONNECTED,
) {
    MaterialTheme(colorScheme = if (mirrored) hudMirrorColorScheme() else MaterialTheme.colorScheme) {
        BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            val scale = minOf(maxWidth.value / DESIGN_WIDTH, maxHeight.value / DESIGN_HEIGHT, 1f)
            Box(Modifier.align(Alignment.Center).size(hudDp(DESIGN_WIDTH, scale), hudDp(DESIGN_HEIGHT, scale))) {
                // the flipped layer: everything but the toggle and, in normal mode, the title and the buttons
                Box(Modifier.matchParentSize().graphicsLayer { scaleX = if (mirrored) MIRROR_FLIP else 1f }) {
                    HudGauge(state, eco, mirrored, scale)
                    PowerLine(eco.instantKw, eco.state, state.ecoMode, Modifier.align(Alignment.TopCenter).offset(y = hudDp(POWER_LINE_TOP, scale)))
                    if (mirrored) {
                        HudMirrorValues(state, scale)
                    } else {
                        HudLeftColumn(state, scale)
                        HudRightColumn(state, scale)
                    }
                }
                if (mirrored) {
                    MirrorToggle(
                        mirrored = true,
                        onMirrorChange = onMirrorChange,
                        diameter = hudDp(MIRROR_BUTTON, scale),
                        modifier = Modifier.align(Alignment.TopStart).padding(start = hudDp(EDGE, scale), top = hudDp(EDGE, scale)),
                    )
                } else {
                    HudTitle(onBack, scale)
                    Row(
                        Modifier.align(Alignment.TopEnd).padding(end = hudDp(EDGE, scale), top = hudDp(EDGE, scale)).height(hudDp(BUTTON, scale)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MirrorToggle(mirrored = false, onMirrorChange = onMirrorChange, diameter = hudDp(BUTTON, scale))
                        // scaled with the HUD: the app bar padding alone would leave no room for the icon
                        BluetoothStateIcon(connection, onBluetoothClick, iconSize = hudDp(ICON, scale), padding = hudDp(ICON_PADDING, scale))
                    }
                }
            }
        }
    }
}

/** Layer 1 and 2 of the power gauge with the speed and its unit in the disc, centred at the design centre. */
@Composable
private fun BoxScope.HudGauge(state: DrivingState, eco: DrivingEco, mirrored: Boolean, scale: Float) {
    val type = ModernTheme.type
    val scheme = MaterialTheme.colorScheme
    val stroke = if (mirrored) MIRROR_STROKE else RING_STROKE
    val unit = stringResource(if (state.milesMode) R.string.unit_SpeedMi else R.string.unit_SpeedKm).trim()
    PowerGauge(
        powerKw = eco.instantKw,
        eco = eco.state,
        ringRadius = hudDp(RING_RADIUS, scale),
        strokeWidth = hudDp(stroke, scale),
        modifier = Modifier
            .align(Alignment.TopCenter)
            .offset(y = hudDp(GAUGE_CENTRE_Y - RING_RADIUS - stroke / 2f, scale))
            .testTag(RING_TAG),
        mirrored = mirrored,
        trackColor = if (mirrored) HudMirrorColors.ringTrack else null,
        ringAlpha = if (mirrored) MIRROR_RING_ALPHA else RING_ALPHA,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                wholeSpeed(state),
                Modifier.testTag(SPEED_TAG),
                style = type.displayHud.copy(
                    fontSize = SPEED_SP.sp,
                    lineHeight = SPEED_SP.sp,
                    fontWeight = if (mirrored) FontWeight.Normal else FontWeight.Light,
                ),
                color = scheme.onSurface,
                maxLines = 1,
            )
            Text(
                unit,
                style = type.cardTitle.copy(fontSize = UNIT_SP.sp, lineHeight = UNIT_LINE_SP.sp),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** Back arrow and the title, top left (normal HUD only). */
@Composable
private fun BoxScope.HudTitle(onBack: () -> Unit, scale: Float) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .align(Alignment.TopStart)
            .padding(start = hudDp(EDGE, scale), top = hudDp(EDGE, scale))
            .height(hudDp(BUTTON, scale))
            .testTag(SECONDARY_TAG),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTooltip(stringResource(R.string.navigate_up)) {
            Box(Modifier.size(hudDp(BUTTON, scale)).clickable(role = Role.Button, onClick = onBack), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.navigate_up), tint = scheme.onSurface)
            }
        }
        Text(stringResource(R.string.title_activity_driving), style = ModernTheme.type.title, color = scheme.onSurface, maxLines = 1)
    }
}

/** Pedal position, wheel torque and usable state of charge, on the left (normal HUD only). */
@Composable
private fun BoxScope.HudLeftColumn(state: DrivingState, scale: Float) {
    val percent = state.pedalProgress * HUD_PERCENT / DrivingState.PEDAL_MAX
    val net = state.accelTorqueProgress - state.brakeTorqueProgress
    // a field without data reads NaN
    val soc = state.stateOfChargeValue?.takeIf { it.isFinite() }?.roundToInt()?.coerceIn(0, HUD_PERCENT) ?: 0
    Column(
        Modifier
            .align(Alignment.TopStart)
            .padding(start = hudDp(COLUMN_EDGE, scale), top = hudDp(COLUMN_TOP, scale))
            .width(hudDp(COLUMN_WIDTH, scale))
            .testTag(SECONDARY_TAG),
        verticalArrangement = Arrangement.spacedBy(hudDp(COLUMN_GAP, scale)),
    ) {
        HudValue(stringResource(R.string.label_pedal), "$percent", "%") {
            PedalBar(state.pedalProgress, DrivingState.PEDAL_MAX)
        }
        HudValue(stringResource(R.string.label_wheel_torque), "$net", stringResource(R.string.unit_Nm)) {
            TorqueBars(state.brakeTorqueProgress, state.maxBrakeProgress, state.accelTorqueProgress)
        }
        HudValue(stringResource(R.string.label_UserSOC), state.stateOfCharge, "%") {
            CanzeProgressBar(soc, HUD_PERCENT, BarStyle.CANZE, height = BAR_HEIGHT)
        }
    }
}

/** Instantaneous consumption, trip consumption and distance to the destination, right aligned (normal HUD only). */
@Composable
private fun BoxScope.HudRightColumn(state: DrivingState, scale: Float) {
    val distanceUnit = stringResource(if (state.milesMode) R.string.unit_Mi else R.string.unit_Km)
    val consumptionUnit = stringResource(if (state.milesMode) R.string.unit_ConsumptionMiAlt else R.string.unit_ConsumptionKm)
    val (trip, tripUnit) = tripConsumption(state)
    Column(
        Modifier
            .align(Alignment.TopEnd)
            .padding(end = hudDp(COLUMN_EDGE, scale), top = hudDp(COLUMN_TOP, scale))
            .width(hudDp(COLUMN_WIDTH, scale))
            .testTag(SECONDARY_TAG),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(hudDp(COLUMN_GAP, scale)),
    ) {
        HudValue(stringResource(R.string.label_InstantConsumption), state.consumption, consumptionUnit, Alignment.End)
        HudValue(stringResource(R.string.label_TripConsumption), trip, tripUnit, Alignment.End)
        HudValue(stringResource(R.string.label_DistToDest), state.distanceToDestination, distanceUnit, Alignment.End)
    }
}

/** The mirror's values: the usable state of charge at the left edge, the range at the right edge. */
@Composable
private fun BoxScope.HudMirrorValues(state: DrivingState, scale: Float) {
    val type = ModernTheme.type
    val scheme = MaterialTheme.colorScheme
    val distanceUnit = stringResource(if (state.milesMode) R.string.unit_Mi else R.string.unit_Km)
    Row(
        Modifier.align(Alignment.CenterStart).padding(start = hudDp(MIRROR_EDGE, scale)).testTag(SOC_TAG),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(state.stateOfCharge, style = type.heroValue, color = scheme.onSurface, maxLines = 1)
        Text("%", Modifier.padding(start = UNIT_GAP), style = type.cardTitle, color = scheme.onSurfaceVariant, maxLines = 1)
    }
    Row(
        Modifier.align(Alignment.CenterEnd).padding(end = hudDp(MIRROR_EDGE, scale)).testTag(RANGE_TAG),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(state.rangeEstimate, style = type.heroValue, color = scheme.onSurface, maxLines = 1)
        Text(distanceUnit, Modifier.padding(start = UNIT_GAP), style = type.cardTitle, color = scheme.onSurfaceVariant, maxLines = 1)
    }
}

/** A label above its value (value 30 sp, unit 14 sp on one baseline) and an optional bar below. */
@Composable
private fun HudValue(
    label: String,
    value: String,
    unit: String,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    bar: @Composable ColumnScope.() -> Unit = {},
) {
    val type = ModernTheme.type
    val scheme = MaterialTheme.colorScheme
    Column(horizontalAlignment = horizontalAlignment, verticalArrangement = Arrangement.spacedBy(VALUE_GAP)) {
        Text(label, style = type.label, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row {
            Text(value, Modifier.alignByBaseline(), style = type.valueKw, color = scheme.onSurface, maxLines = 1)
            if (unit.isNotEmpty()) {
                Text(unit, Modifier.alignByBaseline().padding(start = UNIT_GAP), style = type.cardTitle, color = scheme.onSurfaceVariant, maxLines = 1)
            }
        }
        bar()
    }
}

/** The flip toggle: primaryContainer when the mirror is on. Labelled "Windshield mirror". */
@Composable
private fun MirrorToggle(mirrored: Boolean, onMirrorChange: (Boolean) -> Unit, diameter: Dp, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    IconTooltip(stringResource(R.string.hud_mirror)) {
        Box(
            modifier
                .size(diameter)
                .background(if (mirrored) scheme.primaryContainer else Color.Transparent, CircleShape)
                .testTag(MIRROR_TAG)
                .toggleable(value = mirrored, role = Role.Switch, onValueChange = onMirrorChange),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_flip_mirror),
                contentDescription = stringResource(R.string.hud_mirror),
                modifier = Modifier.size(ICON_SIZE),
                tint = if (mirrored) scheme.onPrimaryContainer else scheme.onSurface,
            )
        }
    }
}

/** A design-size dp value shrunk by the window [scale]. */
private fun hudDp(design: Float, scale: Float): Dp = (design * scale).dp

private const val RING_TAG = "hudRing"
private const val SPEED_TAG = "hudSpeed"
private const val SOC_TAG = "hudSoc"
private const val RANGE_TAG = "hudRange"
private const val MIRROR_TAG = "hudMirrorToggle"
private const val SECONDARY_TAG = "hudSecondary"

/** The design size and the layout positions of spec 3.1, in dp; the gauge centre is at y 165. */
private const val DESIGN_WIDTH = 832f
private const val DESIGN_HEIGHT = 378f
private const val GAUGE_CENTRE_Y = 165f
private const val RING_RADIUS = 135f
private const val RING_STROKE = 20f
private const val MIRROR_STROKE = 24f
private const val POWER_LINE_TOP = 276f
private const val EDGE = 8f
private const val BUTTON = 48f

/** The connection icon in a [BUTTON] high row: 24 high with 12 around it. */
private const val ICON = 24f
private const val ICON_PADDING = 12f
private const val MIRROR_BUTTON = 56f
private const val COLUMN_EDGE = 20f
private const val COLUMN_TOP = 80f
private const val COLUMN_WIDTH = 200f
private const val COLUMN_GAP = 26f
private const val MIRROR_EDGE = 28f

/** Ring alpha of the power arc: 50 % in the HUD, 90 % in the mirror. */
private const val RING_ALPHA = 0.5f
private const val MIRROR_RING_ALPHA = 0.9f

/** Speed in the disc (sp) and its unit below it. */
private const val SPEED_SP = 120
private const val UNIT_SP = 18
private const val UNIT_LINE_SP = 22

private const val MIRROR_FLIP = -1f

private const val PREVIEW_DESTINATION = 12_060f
private const val PREVIEW_TRIP_ODOMETER = 11_900f
private const val PREVIEW_TRIP_DISTANCE = 20f
private const val PREVIEW_TRIP_ENERGY = 3f
private const val HUD_PERCENT = 100
private val BAR_HEIGHT = 12.dp
private val VALUE_GAP = 4.dp
private val UNIT_GAP = 4.dp
private val ICON_SIZE = 24.dp

private fun previewState(realSpeed: Double, dcPowerKw: Double): DrivingState = DrivingViewModel.stateOf(
    DrivingValues(
        dcPowerOut = dcPowerKw,
        pedal = 40.0,
        totalPositiveTorque = 700.0,
        totalNegativeTorque = 0.0,
        totalPotentialResistiveWheelsTorque = -600.0,
        realSpeed = realSpeed,
        stateOfCharge = 64.5,
        rangeEstimate = 150.0,
        odometer = 12_000.0,
        tripMeterB = 120.0,
        tripEnergyB = 18.0,
        ecoMode = 1.0,
    ),
    destinationOdometer = PREVIEW_DESTINATION,
    tripStart = TripStart(PREVIEW_TRIP_ODOMETER, PREVIEW_TRIP_DISTANCE, PREVIEW_TRIP_ENERGY),
    milesMode = false,
)

@PreviewAll
@Composable
private fun DrivingHudEcoPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        DrivingHudScreen(
            previewState(90.0, 12.4),
            DrivingEco(EcoState.ECO, smoothedKw = 9.6, instantKw = 12.4),
            mirrored = false,
            onMirrorChange = {},
            onBack = {},
            onBluetoothClick = {},
        )
    }
}

@PreviewAll
@Composable
private fun DrivingHudRegenPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        DrivingHudScreen(
            previewState(74.0, -35.0),
            DrivingEco(EcoState.REGEN, smoothedKw = -28.0, instantKw = -35.0),
            mirrored = false,
            onMirrorChange = {},
            onBack = {},
            onBluetoothClick = {},
        )
    }
}

@PreviewAll
@Composable
private fun DrivingHudMirrorPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme {
        DrivingHudScreen(
            previewState(90.0, 12.4),
            DrivingEco(EcoState.ECO, smoothedKw = 9.6, instantKw = 12.4),
            mirrored = true,
            onMirrorChange = {},
            onBack = {},
            onBluetoothClick = {},
        )
    }
}
