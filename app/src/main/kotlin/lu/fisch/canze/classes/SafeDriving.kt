package lu.fisch.canze.classes

import android.widget.Toast
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R

/** The safe driving mode: navigation is blocked while the car is driving (state in `AppState`). */
object SafeDriving {
    /** False while driving with the safe driving mode on; then a toast tells the user why. */
    val isSafe: Boolean
        get() {
            val container = CanZeApplication.container
            val safe = !container.appState.isDriving || !container.appState.safeDrivingMode
            if (!safe) {
                container.appContext?.let { Toast.makeText(it, R.string.toast_NotWhileDriving, Toast.LENGTH_LONG).show() }
            }
            return safe
        }
}
