package lu.fisch.canze.ui.components

import android.content.Intent
import android.content.res.Configuration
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.interfaces.DrawSurfaceInterface
import lu.fisch.canze.ui.ComposeMainActivity
import lu.fisch.canze.ui.components.widgets.WidgetDrawEnv
import lu.fisch.canze.ui.components.widgets.drawWidget
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.theme.CanzeColors
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.Drawable
import lu.fisch.canze.widgets.SelectedWidget
import lu.fisch.canze.widgets.WidgetColor
import lu.fisch.canze.widgets.WidgetFactory
import lu.fisch.canze.widgets.WidgetHost
import lu.fisch.canze.widgets.WidgetSpec

/**
 * Opens a widget full screen inside the Compose navigation (provided by `CanzeNavigation`, which
 * pushes `Screen.Widget`). Without it a tapped widget starts `ComposeMainActivity` on that screen.
 */
val LocalWidgetOpener = staticCompositionLocalOf<((Drawable) -> Unit)?> { null }

/**
 * A drawn widget (Tacho, Kompass, Bar, BatteryBar, Plotter, BarGraph, Label, Timeplot) on a Compose
 * screen. Takes the same [WidgetSpec] as a `WidgetView` in XML and registers the same fields; the
 * `Drawable` keeps the data (values, history, options), the painters of `ui/components/widgets`
 * draw it on the Compose canvas (the old XML screens draw the same painters on their surface).
 * A tap opens the widget full screen, as before.
 *
 * Its fields are also kept polled through [obd] while it is shown: the repository counts who polls
 * a field, so a screen or the full-screen widget leaving cannot stop a field this widget needs.
 *
 * Theme colour references of the spec are resolved from [CanzeTheme] tokens.
 */
@Composable
fun CanzeWidget(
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
                    SelectedWidget.drawable = drawable
                    context.startActivity(ComposeMainActivity.intent(context, Screen.Widget))
                }
            }
        },
    )
}

/**
 * Draws [drawable] as `WidgetView` does, again whenever [frame] changes: clipped to its bounds,
 * on white, sized to the canvas, told about landscape / portrait.
 */
@Composable
internal fun DrawableCanvas(drawable: Drawable, frame: () -> Int, modifier: Modifier = Modifier) {
    val palette = CanzeTheme.colors.chart
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val env = remember(palette, landscape) { WidgetDrawEnv(palette = palette, screenLandscape = landscape) }
    Canvas(
        modifier
            // a SurfaceView clips the widget to its bounds (long tacho titles)
            .clipToBounds()
            .onSizeChanged { drawable.onLayout(it.width > it.height) },
    ) {
        frame() // redraw on every repaint()
        drawable.width = size.width.toInt()
        drawable.height = size.height.toInt()
        // DrawThread clears with white before the widget paints its background
        drawRect(Color.White)
        drawWidget(drawable, env)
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
    "colorForeground" -> colors.widgetForeground
    "colorBackground" -> colors.widgetBackground
    else -> WidgetColor.decode(value)
}

@PreviewAll
@Composable
private fun CanzeWidgetPreview() = CanzePreview {
    CanzeWidget(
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
