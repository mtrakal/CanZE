package lu.fisch.canze.widgets

/**
 * The screen a widget sits on. A tap on a widget opens it full screen (`WidgetActivity`); the
 * screen must then not drop the connection in onPause, so the widget sets [widgetClicked].
 */
interface WidgetHost {
    var widgetClicked: Boolean
}
