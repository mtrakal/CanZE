package lu.fisch.canze.ui.modern

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import lu.fisch.canze.domain.driving.eco.EcoThresholds
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.modern.modernColorScheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * An animated vector background in the style of the ZOE dashboard, edge to edge: a near-black
 * base with the colour of [dynamics] (0 blue, 1 green .. 4 purple, see [EcoThresholds.dynamicsOf]) glowing
 * up from the bottom, as soft radial blobs drifting on Lissajous paths. The colour blends over a
 * second; driving further from green (harder regeneration or more power) also moves the blobs faster. Null (no car data) glows a dim grey.
 *
 * It is always dark, whatever the theme: [content] gets the dark modern colour scheme, so its
 * text is light. The clock is read only at draw time, so the animation never recomposes
 * [content]; it is an infinite animation, so Compose tests (and previews) see the first frame.
 */
@Composable
fun DynamicsBackground(
    dynamics: Float?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = ModernTheme.dynamics
    val level = dynamics?.coerceIn(0f, EcoThresholds.DYNAMICS_MAX)
    val main by animateColorAsState(level?.let(palette::colorAt) ?: palette.neutral, tween(COLOR_FADE_MS), label = "dynamicsMain")
    val warmer by animateColorAsState(
        level?.let { palette.colorAt(neighbour(it, NEIGHBOUR)) } ?: palette.neutral,
        tween(COLOR_FADE_MS),
        label = "dynamicsWarmer",
    )
    val calmer by animateColorAsState(
        level?.let { palette.colorAt(neighbour(it, -NEIGHBOUR)) } ?: palette.neutral,
        tween(COLOR_FADE_MS),
        label = "dynamicsCalmer",
    )
    val distance = abs((level ?: EcoThresholds.ECO_LEVEL) - EcoThresholds.ECO_LEVEL)
    val speed = animateFloatAsState(1f + distance * SPEED_PER_LEVEL, tween(COLOR_FADE_MS), label = "dynamicsSpeed")
    // the clock in radians: 2π per BASE_PERIOD_S times the current speed, read only at draw time
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(speed) {
        var last = 0L
        while (true) {
            withInfiniteAnimationFrameMillis { now ->
                if (last != 0L) clock.floatValue += (now - last) / MILLIS_PER_SECOND * TWO_PI / BASE_PERIOD_S * speed.value
                last = now
            }
        }
    }

    Box(
        modifier
            .clipToBounds()
            .drawBehind {
                drawRect(palette.base)
                // the glow rising from the bottom edge, like the horizon of the dashboard
                drawRect(Brush.verticalGradient(0f to palette.base, GLOW_START to palette.base, 1f to main))
                val now = clock.floatValue
                val radius = max(size.width, size.height) * BLOB_RADIUS
                val colors = listOf(main, warmer, main, calmer)
                BLOB_PATHS.forEachIndexed { index, path ->
                    val color = colors[index].copy(alpha = BLOB_ALPHA)
                    val center = Offset(
                        x = size.width * (PATH_CENTER_X + PATH_AMPLITUDE_X * sin(path.freqX * now + path.phase)),
                        y = size.height * (PATH_CENTER_Y + PATH_AMPLITUDE_Y * cos(path.freqY * now + path.phase)),
                    )
                    drawRect(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, radius))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        MaterialTheme(colorScheme = modernColorScheme(dark = true)) { content() }
    }
}

/**
 * The level [delta] away from [level] for a neighbouring blob, on the same side of green: driving
 * never tints a blob blue (blue is regeneration), regeneration never tints one yellow.
 */
private fun neighbour(level: Float, delta: Float): Float = if (level >= EcoThresholds.ECO_LEVEL) {
    (level + delta).coerceAtLeast(EcoThresholds.ECO_LEVEL)
} else {
    (level + delta).coerceAtMost(EcoThresholds.ECO_LEVEL)
}

/** The Lissajous frequencies and phase of one blob. */
private data class BlobPath(val freqX: Int, val freqY: Int, val phase: Float)

private val BLOB_PATHS = listOf(
    BlobPath(1, 2, 0f),
    BlobPath(2, 1, 1.6f),
    BlobPath(1, 3, 3.1f),
    BlobPath(3, 2, 4.7f),
)

private const val COLOR_FADE_MS = 1200
private const val NEIGHBOUR = 0.4f
private const val SPEED_PER_LEVEL = 0.4f
private const val BASE_PERIOD_S = 60f
private const val TWO_PI = (2.0 * Math.PI).toFloat()
private const val MILLIS_PER_SECOND = 1_000f
private const val GLOW_START = 0.35f
private const val PATH_CENTER_X = 0.5f
private const val PATH_AMPLITUDE_X = 0.4f

/** The blobs stay in the lower part: the top of the header stays dark, like the dashboard. */
private const val PATH_CENTER_Y = 0.8f
private const val PATH_AMPLITUDE_Y = 0.25f
private const val BLOB_RADIUS = 0.6f
private const val BLOB_ALPHA = 0.85f

@PreviewAll
@Composable
private fun DynamicsBackgroundRegenPreview() = CanzePreview { DynamicsBackgroundPreviewContent(0f) }

@PreviewAll
@Composable
private fun DynamicsBackgroundEcoPreview() = CanzePreview { DynamicsBackgroundPreviewContent(1f) }

@PreviewAll
@Composable
private fun DynamicsBackgroundYellowPreview() = CanzePreview { DynamicsBackgroundPreviewContent(2f) }

@PreviewAll
@Composable
private fun DynamicsBackgroundRedPreview() = CanzePreview { DynamicsBackgroundPreviewContent(3f) }

@PreviewAll
@Composable
private fun DynamicsBackgroundPurplePreview() = CanzePreview { DynamicsBackgroundPreviewContent(4f) }

@PreviewAll
@Composable
private fun DynamicsBackgroundNeutralPreview() = CanzePreview { DynamicsBackgroundPreviewContent(null) }

@Composable
private fun DynamicsBackgroundPreviewContent(dynamics: Float?) {
    ModernTheme {
        DynamicsBackground(dynamics, Modifier.fillMaxWidth().height(200.dp)) {
            Text(text = "90", style = ModernTheme.type.valueLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
