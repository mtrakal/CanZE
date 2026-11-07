package lu.fisch.canze.ui.widget

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.interfaces.DrawSurfaceInterface
import lu.fisch.canze.interfaces.FieldListener
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.components.DrawableCanvas
import lu.fisch.canze.ui.components.keepPolled
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll
import lu.fisch.canze.widgets.Drawable
import lu.fisch.canze.widgets.WidgetFactory
import lu.fisch.canze.widgets.WidgetSpec
import lu.fisch.canze.widgets.WidgetView

/**
 * A tapped widget full screen (was `WidgetActivity`): the drawable of [WidgetView.selectedDrawable]
 * (the one on the screen below), titled with its title. Its values keep coming while it is shown.
 */
@Composable
fun WidgetRoute(
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    drawable: Drawable? = remember { WidgetView.selectedDrawable },
) {
    val connection by CanZeApplication.container.connectionManager.state.collectAsStateWithLifecycle()
    WidgetScaffold(drawable, connection, onBack, onBluetoothClick, modifier) {
        WidgetScreen(drawable)
    }
}

/** The app bar shows the widget's title (the activity label while there is no widget). */
@Composable
private fun WidgetScaffold(
    drawable: Drawable?,
    connection: ConnectionState,
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val title = drawable?.title ?: stringResource(R.string.title_activity_widget)
    ConnectionScaffold(title, connection, onBack, onBluetoothClick, modifier, content = content)
}

/**
 * `activity_widget.xml` 1:1: the widget filling the screen with 8dp margin, not clickable. Without
 * a widget (the process was restarted) the layout's own default: an empty tacho titled "-".
 *
 * [pollFields] false draws the widget without listening to or polling its fields (screenshot tests).
 */
@Composable
fun WidgetScreen(
    drawable: Drawable?,
    modifier: Modifier = Modifier,
    pollFields: Boolean = true,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    obd: () -> ObdRepository = { CanZeApplication.container.obdRepository },
) {
    val fallback = remember { lazy { WidgetFactory.create(DEFAULT_WIDGET, NO_SURFACE)?.drawable } }
    val shown = drawable ?: fallback.value ?: return
    FullScreenDrawable(
        shown,
        pollFields,
        ioDispatcher,
        obd,
        modifier
            .fillMaxSize()
            .padding(CanzeTheme.spacing.widget),
    )
}

/**
 * Draws the drawable of the screen below, which is no longer composed: repaints come here, field
 * updates through own listeners (the screen below removed its own), the fields stay polled.
 * Leaving gives the drawable back its surface and resets it, as `WidgetActivity.onDestroy`.
 */
@Composable
private fun FullScreenDrawable(
    drawable: Drawable,
    pollFields: Boolean,
    ioDispatcher: CoroutineDispatcher,
    obd: () -> ObdRepository,
    modifier: Modifier = Modifier,
) {
    var frame by remember { mutableIntStateOf(0) }
    DisposableEffect(drawable) {
        val previous = drawable.drawSurface
        drawable.drawSurface = object : DrawSurfaceInterface {
            override fun repaint() {
                frame++
            }
        }
        onDispose {
            drawable.drawSurface = previous
            drawable.reset()
        }
    }
    if (pollFields) {
        DisposableEffect(drawable) {
            val listener = FieldListener { drawable.onFieldUpdateEvent(it) }
            val fields = drawable.sids.mapNotNull { MainActivity.fields.getBySID(it) }
            fields.forEach { it.addListener(listener) }
            onDispose { fields.forEach { it.removeListener(listener) } }
        }
        val currentObd by rememberUpdatedState(obd)
        LaunchedEffect(drawable) { keepPolled(drawable, currentObd) }
    }
    LaunchedEffect(drawable) {
        // as WidgetView.surfaceCreated
        withContext(ioDispatcher) { drawable.loadValuesFromDatabase() }
        frame++
    }
    DrawableCanvas(drawable, frame = { frame }, modifier)
}

/** The drawable is drawn by its screen, which repaints on its own. */
private val NO_SURFACE = object : DrawSurfaceInterface {
    override fun repaint() = Unit
}

/** The `WidgetView` of `activity_widget.xml` as the layout defines it (shown without a selected widget). */
private val DEFAULT_WIDGET = WidgetSpec(
    widget = "Tacho",
    fieldSID = "",
    text = "-",
    axisMinY = "0",
    axisMaxY = "100",
    majorTicks = "10",
    minorTicks = "5",
)

@PreviewAll
@Composable
private fun WidgetScreenPreview() = CanzePreview {
    val drawable = remember {
        WidgetFactory.create(
            WidgetSpec("Tacho", text = "Speed (km/h)", axisMinY = "0", axisMaxY = "140", majorTicks = "10", minorTicks = "5"),
            NO_SURFACE,
        )?.drawable
    }
    WidgetScreen(drawable, pollFields = false)
}
