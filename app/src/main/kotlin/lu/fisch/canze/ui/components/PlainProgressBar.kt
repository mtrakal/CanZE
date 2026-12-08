package lu.fisch.canze.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * `ProgressBar` with `progressBarStyleHorizontal` and the platform drawable: a thin line centred
 * in [height] (`minHeight`), the track over the whole width and [progress] between [min] and [max]
 * in the accent of the device.
 */
@Composable
fun PlainProgressBar(progress: Int, min: Int, max: Int, modifier: Modifier = Modifier, height: Dp = CanzeTheme.dimens.progressBarHeight) {
    val colors = CanzeTheme.colors
    val line = CanzeTheme.dimens.progressLineHeight
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .drawBehind {
                val lineHeight = line.toPx()
                val top = (size.height - lineHeight) / 2
                drawRect(colors.progressTrack, Offset(0f, top), Size(size.width, lineHeight))
                val fraction = if (max <= min) 0f else ((progress - min).toFloat() / (max - min)).coerceIn(0f, 1f)
                drawRect(colors.progress, Offset(0f, top), Size(size.width * fraction, lineHeight))
            },
    )
}

@PreviewAll
@Composable
private fun PlainProgressBarPreview() = CanzePreview {
    Column {
        PlainProgressBar(progress = 0, min = -2048, max = 2048)
        PlainProgressBar(progress = 1500, min = -2048, max = 2048)
    }
}
