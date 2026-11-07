package lu.fisch.canze.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import lu.fisch.canze.R
import lu.fisch.canze.ui.theme.CanzeColors
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * A plain `TextView`: default text style (14sp) and the secondary text colour, as the View theme
 * draws a `TextView` without `textColor`. Pass a [style] from `CanzeTheme.text` where the XML set
 * a `textSize`.
 */
@Composable
fun ViewText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = CanzeTheme.text.body,
    color: Color = CanzeTheme.colors.textSecondary,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) = Text(text, modifier, color = color, style = style, textAlign = textAlign, maxLines = maxLines)

/**
 * `Widget.AppCompat.Button` (`style="?android:attr/button"`): grey 2dp-rounded background inset
 * 4dp × 6dp in its bounds, 2dp shadow (none when disabled), 14sp medium caps text, at least 48dp × 88dp; [icon] is the
 * `drawableStart` of the menu buttons.
 */
@Composable
fun CanzeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: Painter? = null,
) {
    val colors = CanzeTheme.colors
    val dimens = CanzeTheme.dimens
    val shape = androidx.compose.material3.MaterialTheme.shapes.small
    Box(
        modifier
            .defaultMinSize(dimens.buttonMinWidth, dimens.buttonMinHeight)
            .padding(horizontal = dimens.buttonInsetHorizontal, vertical = dimens.buttonInsetVertical)
            // a disabled AppCompat button has no elevation
            .then(if (enabled) Modifier.shadow(dimens.buttonElevation, shape) else Modifier)
            .clip(shape)
            .background(colors.button)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = dimens.buttonPaddingHorizontal, vertical = dimens.buttonPaddingVertical),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) {
                Image(icon, contentDescription = null, modifier = Modifier.size(dimens.buttonIcon))
            }
            Text(
                text.uppercase(),
                // the text keeps the button's vertical padding: two-line labels make the button higher than the icon
                if (icon !=
                    null
                ) {
                    Modifier.weight(
                        1f,
                    ).padding(start = dimens.buttonIconGap, top = dimens.buttonTextPaddingVertical, bottom = dimens.buttonTextPaddingVertical)
                } else {
                    Modifier
                },
                color = if (enabled) colors.onButton else colors.textDisabled,
                style = CanzeTheme.text.button,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** `android:centerY="0.5"` of the track gradient. */
private const val TRACK_CENTER = 0.5f

/** The `progressDrawable`s of the horizontal progress bars. */
enum class BarStyle(
    /** Horizontal gradient of the progress part (left to right). */
    val progress: (CanzeColors) -> List<Color>,
    /** `clip android:gravity="right"`: the bar grows from the right edge. */
    val fromRight: Boolean = false,
    /** The grey track (fading in from the top); the "aim" bars have none. */
    val track: Boolean = true,
) {
    /** `progressbar_canze`. */
    CANZE({ listOf(it.chart.barGreen, it.chart.barBlue, it.chart.barPurple) }),

    /** `progressbar_canze_green`. */
    GREEN({ listOf(it.chart.barGreen, it.chart.lime) }),

    /** `progressbar_canze_red`. */
    RED({ listOf(it.chart.darkRed, it.chart.barRed) }),

    /** `progressbar_canze_accel`. */
    ACCEL({ listOf(it.chart.barGreen, it.chart.dodgerBlue, it.chart.darkViolet) }),

    /** `progressbar_canze_decel`. */
    DECEL({ listOf(it.chart.barTeal, it.chart.barTeal, it.chart.barGreen) }, fromRight = true),

    /** `progressbar_canze_decel_aim`. */
    DECEL_AIM({ listOf(it.chart.dodgerBlue, it.chart.dodgerBlue) }, fromRight = true, track = false),

    /** `progressbar_canze_decel_aimright`. */
    DECEL_AIM_RIGHT({ listOf(it.chart.dodgerBlue, it.chart.dodgerBlue) }, track = false),
}

/**
 * `ProgressBar` with `progressBarStyleHorizontal` and one of the CanZE drawables: [progress] of
 * [max] filled, the gradient spanning the whole width and clipped to the progress (as a `clip`
 * drawable). [height] is the `minHeight` / `layout_height` of the XML (25dp for most).
 */
@Composable
fun CanzeProgressBar(progress: Int, max: Int, style: BarStyle, modifier: Modifier = Modifier, height: Dp = CanzeTheme.dimens.progressBarHeight) {
    val colors = CanzeTheme.colors
    val track = colors.button
    val gradient = style.progress(colors)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .drawBehind {
                if (style.track) {
                    // gradient angle 270: start colour (none) at the top, colorButtonNormal from the middle
                    drawRect(Brush.verticalGradient(0f to Color.Transparent, TRACK_CENTER to track, 1f to track))
                }
                val fraction = if (max <= 0) 0f else (progress.toFloat() / max).coerceIn(0f, 1f)
                val width = size.width * fraction
                val left = if (style.fromRight) size.width - width else 0f
                drawRect(Brush.horizontalGradient(gradient, startX = 0f, endX = size.width), Offset(left, 0f), Size(width, size.height))
            },
    )
}

@PreviewAll
@Composable
private fun ViewTextPreview() = CanzePreview {
    ViewText("Requested Torque")
}

@PreviewAll
@Composable
private fun CanzeButtonPreview() = CanzePreview {
    Row {
        CanzeButton("Query", onClick = {}, modifier = Modifier.weight(1f))
        CanzeButton("Battery", onClick = {}, modifier = Modifier.weight(1f), icon = painterResource(R.drawable.button_battery))
    }
}

@PreviewAll
@Composable
private fun CanzeProgressBarPreview() = CanzePreview {
    Column {
        BarStyle.entries.forEach { style -> CanzeProgressBar(progress = PREVIEW_PROGRESS, max = PREVIEW_MAX, style = style) }
    }
}

private const val PREVIEW_PROGRESS = 1200
private const val PREVIEW_MAX = 2048
