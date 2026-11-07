package lu.fisch.canze.ui.components

import android.content.Intent
import android.graphics.Paint
import android.graphics.PaintFlagsDrawFilter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lu.fisch.awt.Color
import lu.fisch.awt.Graphics
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.activities.WidgetActivity
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.interfaces.DrawSurfaceInterface
import lu.fisch.canze.ui.theme.CanzeColors
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.Drawable
import lu.fisch.canze.widgets.WidgetFactory
import lu.fisch.canze.widgets.WidgetHost
import lu.fisch.canze.widgets.WidgetSpec
import lu.fisch.canze.widgets.WidgetView

/**
 * Opens a widget full screen inside the Compose navigation (provided by `CanzeNavigation`, which
 * pushes `Screen.Widget`). Without it a tapped widget starts `WidgetActivity`, as before.
 */
val LocalWidgetOpener = staticCompositionLocalOf<((Drawable) -> Unit)?> { null }

/**
 * One of today's drawn widgets (Tacho, Plotter, Label, …) on a Compose screen, until the widgets
 * are redrawn in Compose (4.8). Takes the same [WidgetSpec] as a `WidgetView` in XML, registers
 * the same fields and draws the same `Drawable`, but on the Compose canvas instead of a
 * `SurfaceView` (so it shows in screenshots and needs no draw thread). A tap opens the widget
 * full screen, as before.
 *
 * Its fields are also kept polled through [obd] while it is shown: the repository counts who polls
 * a field, so a screen or the full-screen widget leaving cannot stop a field this widget needs.
 *
 * Theme colour references of the spec are resolved from [CanzeTheme] tokens.
 */
@Composable
fun LegacyWidget(
    spec: WidgetSpec,
    modifier: Modifier = Modifier,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    obd: () -> ObdRepository = { CanZeApplication.container.obdRepository },
) {
    val colors = CanzeTheme.colors
    val context = LocalContext.current
    val openWidget = LocalWidgetOpener.current
    var frame by remember { mutableIntStateOf(0) }
    val built = remember(spec) {
        // repaint() comes from the poller thread; a state write from there is allowed
        val surface = object : DrawSurfaceInterface {
            override fun repaint() {
                frame++
            }
        }
        WidgetFactory.create(spec, surface) { colorOf(it, colors) }
    } ?: return

    DisposableEffect(built) {
        onDispose { WidgetFactory.freeListeners(built) }
    }
    LaunchedEffect(built) {
        // as WidgetView.surfaceCreated: the plotters show the stored history at once
        withContext(ioDispatcher) { built.drawable.loadValuesFromDatabase() }
        frame++
    }
    val currentObd by rememberUpdatedState(obd)
    LaunchedEffect(built) { keepPolled(built.drawable, currentObd) }

    val drawable = built.drawable
    DrawableCanvas(
        drawable,
        frame = { frame },
        modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
            if (MainActivity.isSafe) {
                if (openWidget != null) {
                    // same activity: the connection stays, WidgetHost.widgetClicked is not needed
                    openWidget(drawable)
                } else {
                    (context as? WidgetHost)?.widgetClicked = true
                    WidgetView.selectedDrawable = drawable
                    context.startActivity(Intent(context, WidgetActivity::class.java))
                }
            }
        },
    )
}

/**
 * Draws [drawable] as `WidgetView` did, again whenever [frame] changes: clipped to its bounds,
 * on white, sized to the canvas, told about landscape / portrait.
 */
@Composable
internal fun DrawableCanvas(drawable: Drawable, frame: () -> Int, modifier: Modifier = Modifier) {
    Canvas(
        modifier
            // a SurfaceView clips the widget to its bounds (long tacho titles)
            .clipToBounds()
            .onSizeChanged { drawable.onLayout(it.width > it.height) },
    ) {
        frame() // redraw on every repaint()
        drawable.width = size.width.toInt()
        drawable.height = size.height.toInt()
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.drawFilter = PaintFlagsDrawFilter(1, Paint.ANTI_ALIAS_FLAG)
            // DrawThread clears with white before the widget paints its background
            native.drawRect(0f, 0f, size.width, size.height, Paint().apply { color = android.graphics.Color.WHITE })
            drawable.draw(Graphics(native))
        }
    }
}

/**
 * Polls the fields of [drawable] through the repository at the widget's intervals (no interval:
 * the frame rate, as `WidgetFactory`) until cancelled. Nothing without fields (screenshots).
 */
internal suspend fun keepPolled(drawable: Drawable, obd: () -> ObdRepository) {
    val sids = drawable.sids.filterNotNull()
    if (sids.isEmpty()) return
    val repository = obd()
    val byInterval = sids.groupBy { sid -> drawable.intervals?.getInterval(sid)?.takeIf { it != NO_INTERVAL } ?: ObdRepository.INTERVAL_FRAME_RATE }
    coroutineScope {
        for ((interval, group) in byInterval) launch { repository.observe(group, interval).collect {} }
    }
}

/** `Intervals.getInterval` of a field without an interval. */
private const val NO_INTERVAL = -1

/** A colour of a widget attribute: theme references from the tokens, everything else as before. */
internal fun colorOf(value: String, colors: CanzeColors): Color = when (value.substringAfterLast('/')) {
    "colorForeground" -> colors.widgetForeground.toAwt()
    "colorBackground" -> colors.widgetBackground.toAwt()
    else -> Color.decode(value)
}

private fun androidx.compose.ui.graphics.Color.toAwt(): Color {
    val argb = toArgb()
    return Color(
        android.graphics.Color.alpha(argb),
        android.graphics.Color.red(argb),
        android.graphics.Color.green(argb),
        android.graphics.Color.blue(argb),
    )
}

@PreviewAll
@Composable
private fun LegacyWidgetPreview() = CanzePreview {
    LegacyWidget(
        WidgetSpec(
            widget = "Plotter",
            text = "Cell Voltages (V)",
            axisMinY = "3",
            axisMaxY = "5",
            majorTicks = "1",
            minorTicks = "0",
            foregroundColor = "?android:attr/colorForeground",
            backgroundColor = "?android:attr/colorBackground",
        ),
        Modifier.fillMaxWidth().height(CanzeTheme.dimens.appBarHeight * PREVIEW_HEIGHT_FACTOR),
    )
}

private const val PREVIEW_HEIGHT_FACTOR = 4
