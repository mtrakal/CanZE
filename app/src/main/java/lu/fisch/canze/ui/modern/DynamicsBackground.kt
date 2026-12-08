package lu.fisch.canze.ui.modern

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import lu.fisch.canze.domain.driving.eco.EcoThresholds
import lu.fisch.canze.ui.theme.modern.ModernShapeTokens
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * An animated vector background: soft radial colour blobs drifting on Lissajous paths over the
 * surface. The colours follow [dynamics] (0 green .. 3 purple, see [EcoThresholds.dynamicsOf]) and
 * blend over a second; more dynamic driving also moves the blobs faster. Null (no car data) is a
 * calm neutral. The clock is read only at draw time, so the animation never recomposes [content];
 * it is an infinite animation, so Compose tests (and previews) see the first frame.
 */
@Composable
fun DynamicsBackground(
    dynamics: Float?,
    modifier: Modifier = Modifier,
    shape: Shape = ModernShapeTokens.hero,
    content: @Composable BoxScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = ModernTheme.dynamics
    val neutral = scheme.surfaceContainerHighest
    val level = dynamics?.coerceIn(0f, EcoThresholds.DYNAMICS_MAX)
    val main by animateColorAsState(level?.let(palette::colorAt) ?: neutral, tween(COLOR_FADE_MS), label = "dynamicsMain")
    val warmer by animateColorAsState(level?.let { palette.colorAt(it + NEIGHBOUR) } ?: neutral, tween(COLOR_FADE_MS), label = "dynamicsWarmer")
    val calmer by animateColorAsState(level?.let { palette.colorAt(it - NEIGHBOUR) } ?: neutral, tween(COLOR_FADE_MS), label = "dynamicsCalmer")
    val speed = animateFloatAsState(1f + (level ?: 0f) * SPEED_PER_LEVEL, tween(COLOR_FADE_MS), label = "dynamicsSpeed")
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
    val base = scheme.surfaceContainer
    val alpha = if (scheme.surface.luminance() < DARK_SURFACE_LUMINANCE) BLOB_ALPHA_DARK else BLOB_ALPHA_LIGHT

    Box(
        modifier
            .clip(shape)
            .drawBehind {
                drawRect(base)
                val now = clock.floatValue
                val radius = max(size.width, size.height) * BLOB_RADIUS
                val colors = listOf(main, warmer, main, calmer)
                BLOB_PATHS.forEachIndexed { index, path ->
                    val color = colors[index].copy(alpha = alpha)
                    val center = Offset(
                        x = size.width * (PATH_CENTER + PATH_AMPLITUDE * sin(path.freqX * now + path.phase)),
                        y = size.height * (PATH_CENTER + PATH_AMPLITUDE * cos(path.freqY * now + path.phase)),
                    )
                    drawRect(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, radius))
                }
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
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
private const val NEIGHBOUR = 0.6f
private const val SPEED_PER_LEVEL = 1f
private const val BASE_PERIOD_S = 18f
private const val TWO_PI = (2.0 * Math.PI).toFloat()
private const val MILLIS_PER_SECOND = 1_000f
private const val PATH_CENTER = 0.5f
private const val PATH_AMPLITUDE = 0.35f
private const val BLOB_RADIUS = 0.7f
private const val BLOB_ALPHA_LIGHT = 0.55f
private const val BLOB_ALPHA_DARK = 0.5f
private const val DARK_SURFACE_LUMINANCE = 0.5f

@PreviewAll
@Composable
private fun DynamicsBackgroundEcoPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { DynamicsBackgroundPreviewContent(0f) }
}

@PreviewAll
@Composable
private fun DynamicsBackgroundBluePreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { DynamicsBackgroundPreviewContent(1f) }
}

@PreviewAll
@Composable
private fun DynamicsBackgroundYellowPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { DynamicsBackgroundPreviewContent(2f) }
}

@PreviewAll
@Composable
private fun DynamicsBackgroundPurplePreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { DynamicsBackgroundPreviewContent(3f) }
}

@PreviewAll
@Composable
private fun DynamicsBackgroundNeutralPreview() = CanzePreview(modifier = Modifier.padding(16.dp)) {
    ModernTheme { DynamicsBackgroundPreviewContent(null) }
}

@Composable
private fun DynamicsBackgroundPreviewContent(dynamics: Float?) {
    DynamicsBackground(dynamics, Modifier.fillMaxWidth().height(200.dp)) {
        Text(text = "90", style = ModernTheme.type.valueLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}
