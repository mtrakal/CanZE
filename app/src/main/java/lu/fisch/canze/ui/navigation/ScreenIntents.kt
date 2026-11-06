package lu.fisch.canze.ui.navigation

import android.content.Context
import android.content.Intent
import lu.fisch.canze.ui.ComposeMainActivity

/**
 * Where a menu button, the startup setting or a custom button goes: the Compose screen if the
 * activity has been converted, the activity otherwise. All places that start a screen activity
 * use this, so converting a screen only needs an entry in [Screens.byActivity].
 */
object ScreenIntents {
    fun forActivity(context: Context, activity: Class<*>?): Intent {
        val screen = activity?.let { Screens.byActivity[it] }
        return if (screen != null) ComposeMainActivity.intent(context, screen) else Intent(context, activity)
    }
}
