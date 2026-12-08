package lu.fisch.canze.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import kotlin.math.roundToInt
import lu.fisch.canze.ui.theme.CanzeDimens
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.ChartColors
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * `SeekBar` with `style="@android:style/Widget.SeekBar"` (the pre-Holo look): a 20dp yellow on grey
 * gradient track with 5dp corners, cut around a grey thumb (`splitTrack`), 16dp start and end
 * padding. A tap or drag sets the progress as `AbsSeekBar` does (rounded position on the track);
 * [onProgressChange] gets every new value.
 */
@Composable
fun CanzeSeekBar(progress: Int, max: Int, onProgressChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val dimens = CanzeTheme.dimens
    val chart = CanzeTheme.colors.chart
    val onChange by rememberUpdatedState(onProgressChange)
    val currentMax by rememberUpdatedState(max)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(dimens.seekBarHeight)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(progress.toFloat(), 0f..max.toFloat())
                setProgress { value ->
                    onChange(value.roundToInt().coerceIn(0, max))
                    true
                }
            }
            .pointerInput(Unit) {
                val padding = dimens.seekBarPadding.toPx()
                fun progressAt(x: Float): Int {
                    val available = size.width - 2 * padding
                    val fraction = if (available <= 0) 0f else ((x - padding) / available).coerceIn(0f, 1f)
                    return (fraction * currentMax).roundToInt()
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    onChange(progressAt(down.position.x))
                    drag(down.id) { change ->
                        change.consume()
                        onChange(progressAt(change.position.x))
                    }
                }
            },
    ) {
        val fraction = if (max <= 0) 0f else (progress.toFloat() / max).coerceIn(0f, 1f)
        drawSeekBar(fraction, dimens, chart)
    }
}

private fun DrawScope.drawSeekBar(fraction: Float, dimens: CanzeDimens, chart: ChartColors) {
    val padding = dimens.seekBarPadding.toPx()
    val trackHeight = dimens.seekBarTrackHeight.toPx()
    val trackTop = (size.height - trackHeight) / 2
    val trackWidth = size.width - 2 * padding
    val thumbX = padding + trackWidth * fraction
    val gap = dimens.seekBarThumbGap.toPx() / 2
    val corner = CornerRadius(dimens.seekBarCorner.toPx())
    val trackSize = Size(trackWidth, trackHeight)
    val trackOffset = Offset(padding, trackTop)

    fun gradient(top: Color, center: Color, bottom: Color) =
        Brush.verticalGradient(0f to top, PROGRESS_CENTER to center, 1f to bottom, startY = trackTop, endY = trackTop + trackHeight)

    // the track right of the thumb, the progress left of it
    clipRect(left = thumbX + gap) {
        drawRoundRect(gradient(chart.seekTrackTop, chart.seekTrackCenter, chart.seekTrackBottom), trackOffset, trackSize, corner)
    }
    clipRect(right = thumbX - gap) {
        drawRoundRect(gradient(chart.seekProgressTop, chart.seekProgressCenter, chart.seekProgressBottom), trackOffset, trackSize, corner)
    }
    drawThumb(thumbX, dimens, chart)
}

private fun DrawScope.drawThumb(centerX: Float, dimens: CanzeDimens, chart: ChartColors) {
    val width = dimens.seekBarThumbWidth.toPx()
    val height = dimens.seekBarThumbHeight.toPx()
    val left = centerX - width / 2
    val top = (size.height - height) / 2
    val corner = dimens.seekBarThumbCorner.toPx()
    val shadow = dimens.seekBarThumbShadow.toPx()
    // the soft shadow around the thumb
    for (step in SHADOW_STEPS downTo 1) {
        val grow = shadow * step / SHADOW_STEPS
        drawRoundRect(
            chart.seekThumbShadow.copy(alpha = chart.seekThumbShadow.alpha / SHADOW_STEPS),
            Offset(left - grow, top - grow),
            Size(width + 2 * grow, height + 2 * grow),
            CornerRadius(corner + grow),
        )
    }
    drawRoundRect(
        Brush.verticalGradient(
            0f to chart.seekThumbLight,
            THUMB_DARK to chart.seekThumbDark,
            THUMB_EDGE to chart.seekThumbDark,
            1f to chart.seekThumbEdge,
            startY = top,
            endY = top + height,
        ),
        Offset(left, top),
        Size(width, height),
        CornerRadius(corner),
    )
    val stroke = dimens.widgetBorder.toPx()
    drawRoundRect(
        chart.seekThumbOutline,
        Offset(left + stroke / 2, top + stroke / 2),
        Size(width - stroke, height - stroke),
        CornerRadius(corner),
        style = Stroke(stroke),
    )
}

/** `centerY="0.75"` of the `progress_horizontal` gradients. */
private const val PROGRESS_CENTER = 0.75f

/** Where the thumb gradient reaches its darkest grey and turns lighter again. */
private const val THUMB_DARK = 0.65f
private const val THUMB_EDGE = 0.85f

/** Rings of the thumb shadow. */
private const val SHADOW_STEPS = 4

private const val PREVIEW_PROGRESS = 60
private const val PREVIEW_MAX = 100

@PreviewAll
@Composable
private fun CanzeSeekBarPreview() = CanzePreview {
    CanzeSeekBar(progress = PREVIEW_PROGRESS, max = PREVIEW_MAX, onProgressChange = {})
}
