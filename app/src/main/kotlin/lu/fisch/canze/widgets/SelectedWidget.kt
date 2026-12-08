package lu.fisch.canze.widgets

/** The widget a tap opened full screen (`Screen.Widget`); shared between the screen below and it. */
object SelectedWidget {
    @Volatile
    var drawable: Drawable? = null
}
