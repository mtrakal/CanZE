package lu.fisch.canze.ui.components.widgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.ui.components.DrawableCanvas
import lu.fisch.canze.widgets.Drawable

/** A widget of a preview: drawn once, without fields to listen to. */
@Composable
internal fun WidgetPreviewCanvas(drawable: Drawable, modifier: Modifier = Modifier) {
    DrawableCanvas(drawable, frame = { 0 }, modifier)
}

/** A field of a preview (or test) holding [value], with [decimals]; for all cars ([options]). */
internal fun previewField(decimals: Int, value: Double, sid: String = PREVIEW_SID, options: Short = ALL_CARS): Field {
    val frame = Frame(PREVIEW_FRAME_ID, 0, null, null, null)
    return Field(sid, frame, 0, LAST_BIT, 1.0, decimals, 0, "", "", options, sid, "").apply { setValue(value) }
}

private const val PREVIEW_SID = "preview"
private const val PREVIEW_FRAME_ID = 0x7ff
private const val LAST_BIT: Short = 31

/** The car bits of the field options (`CarInfo.CAR_*`). */
private const val ALL_CARS: Short = 0xFF
