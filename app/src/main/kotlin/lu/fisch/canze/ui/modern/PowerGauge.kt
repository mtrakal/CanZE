package lu.fisch.canze.ui.modern

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import lu.fisch.canze.R
import lu.fisch.canze.domain.driving.eco.EcoState
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * Two-layer power gauge. Layer 1 is the open ring with the instantaneous power (the ring never
 * takes the eco colour). Layer 2 is the inner disc, tinted with the smoothed eco colour [eco] and
 * closed at the bottom by a straight chord, drawn only with [showDisc] (the modern driving screen
 * has a [DynamicsBackground] instead). [content] (speed and unit) sits centred in the disc.
 */
@Composable
fun PowerGauge(
    powerKw: Double?,
    eco: EcoState,
    ringRadius: Dp,
    strokeWidth: Dp,
    modifier: Modifier = Modifier,
    mirrored: Boolean = false,
    /** The track colour; null for the outlineVariant role. */
    trackColor: Color? = null,
    /** The alpha of the power arc. */
    ringAlpha: Float = POWER_ALPHA,
    /** Draws the eco disc (layer 2); false when the gauge sits on a [DynamicsBackground]. */
    showDisc: Boolean = true,
    /** The ring around the power dot; null for the surface role, [Color.Transparent] for none (on a [DynamicsBackground]). */
    dotOutline: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val ecoColors = ModernTheme.eco
    val description = stringResource(
        R.string.gauge_power_description,
        formatPowerKw(powerKw),
        stringResource(ecoStateLabelRes(eco)),
    )
    val powerColor = if ((powerKw ?: 0.0) < 0.0) ecoColors.regen else scheme.primary
    val discColor = ecoColors.colorOf(eco, scheme.outline).copy(alpha = if (mirrored) DISC_ALPHA_MIRRORED else DISC_ALPHA)

    Box(
        modifier
            .size(ringRadius * 2 + strokeWidth)
            .semantics(mergeDescendants = true) { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val geometry = GaugeGeometry(
                ringRadius = ringRadius.toPx(),
                strokeWidth = strokeWidth.toPx(),
                center = Offset(size.width / 2f, size.height / 2f),
            )
            drawRing(
                geometry,
                powerKw,
                track = trackColor ?: scheme.outlineVariant,
                powerColor = powerColor,
                surface = dotOutline ?: scheme.surface,
                ringAlpha = ringAlpha,
            )
            if (showDisc && eco != EcoState.NEUTRAL) drawDisc(geometry, color = discColor)
        }
        content()
    }
}

/** Layer 1: the track, the power arc from zero power, and the dot at the current value. */
private fun DrawScope.drawRing(geometry: GaugeGeometry, powerKw: Double?, track: Color, powerColor: Color, surface: Color, ringAlpha: Float) {
    val ringTopLeft = Offset(geometry.center.x - geometry.ringRadius, geometry.center.y - geometry.ringRadius)
    val ringSize = Size(geometry.ringRadius * 2f, geometry.ringRadius * 2f)
    val ringStroke = Stroke(width = geometry.strokeWidth, cap = StrokeCap.Round)
    drawArc(
        color = track,
        startAngle = GaugeGeometry.START_DEG,
        sweepAngle = GaugeGeometry.SWEEP_DEG,
        useCenter = false,
        topLeft = ringTopLeft,
        size = ringSize,
        style = ringStroke,
    )
    val arc = GaugeGeometry.powerArc(powerKw)
    if (arc.sweepAngle != 0f) {
        drawArc(
            color = powerColor.copy(alpha = ringAlpha),
            startAngle = arc.startAngle,
            sweepAngle = arc.sweepAngle,
            useCenter = false,
            topLeft = ringTopLeft,
            size = ringSize,
            style = ringStroke,
        )
    }
    val dot = geometry.dotPosition(powerKw)
    drawCircle(color = surface, radius = DOT_RADIUS.toPx() + DOT_OUTLINE.toPx(), center = dot)
    drawCircle(color = powerColor, radius = DOT_RADIUS.toPx(), center = dot)
}

/** Layer 2: the disc, the arc of the ring closed by the chord (the straight line between its ends). */
private fun DrawScope.drawDisc(geometry: GaugeGeometry, color: Color) {
    val discRadius = geometry.ringRadius - geometry.strokeWidth / 2f - DISC_GAP.toPx()
    val angles = geometry.discAngles()
    val center = geometry.center
    val path = Path().apply {
        arcTo(
            rect = Rect(
                left = center.x - discRadius,
                top = center.y - discRadius,
                right = center.x + discRadius,
                bottom = center.y + discRadius,
            ),
            startAngleDegrees = angles.startAngle,
            sweepAngleDegrees = angles.sweepAngle,
            forceMoveTo = true,
        )
        close()
    }
    drawPath(path = path, color = color)
}

private const val DISC_ALPHA = 0.24f
private const val DISC_ALPHA_MIRRORED = 0.34f
private const val POWER_ALPHA = 0.5f
private val DOT_RADIUS: Dp = 9.dp
private val DOT_OUTLINE: Dp = 3.dp
private val DISC_GAP: Dp = 4.dp

@PreviewAll
@Composable
private fun PowerGaugeEcoPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { PowerGaugePreviewContent(9.6, EcoState.ECO) }
}

@PreviewAll
@Composable
private fun PowerGaugeRegenPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { PowerGaugePreviewContent(-35.0, EcoState.REGEN) }
}

@PreviewAll
@Composable
private fun PowerGaugeNormalPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { PowerGaugePreviewContent(28.4, EcoState.NORMAL) }
}

@PreviewAll
@Composable
private fun PowerGaugeHighPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { PowerGaugePreviewContent(63.0, EcoState.HIGH) }
}

@PreviewAll
@Composable
private fun PowerGaugeNeutralPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { PowerGaugePreviewContent(null, EcoState.NEUTRAL) }
}

@Composable
private fun PowerGaugePreviewContent(powerKw: Double?, eco: EcoState) {
    PowerGauge(powerKw = powerKw, eco = eco, ringRadius = 86.dp, strokeWidth = 16.dp) {
        Text(text = "90", style = ModernTheme.type.valueLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}
