package lu.fisch.canze.ui.main

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Point
import android.os.Process
import android.text.Html
import lu.fisch.canze.R
import lu.fisch.canze.classes.AppStrings
import lu.fisch.canze.domain.settings.SettingsRepository

/** The disclaimer of the first start (was inline in `MainActivity.onResume`): declining kills the app. */
@Suppress("DEPRECATION")
object DisclaimerDialog {
    private const val SMALL_SCREEN_DP = 480

    fun show(activity: Activity, settings: SettingsRepository) {
        val builder = AlertDialog.Builder(activity)
        builder.setTitle(R.string.prompt_Disclaimer)

        var yes: String = AppStrings.getStringSingle(R.string.prompt_Accept)
        var no: String = AppStrings.getStringSingle(R.string.prompt_Decline)

        val size = Point()
        activity.windowManager.defaultDisplay.getSize(size)
        val density = activity.resources.displayMetrics.scaledDensity
        if (size.x / density <= SMALL_SCREEN_DP || size.y / density <= SMALL_SCREEN_DP) {
            yes = AppStrings.getStringSingle(R.string.default_Yes)
            no = AppStrings.getStringSingle(R.string.default_No)
        }

        builder
            .setMessage(Html.fromHtml(AppStrings.getStringSingle(R.string.prompt_DisclaimerText)))
            .setCancelable(true)
            .setPositiveButton(yes) { dialog, _ ->
                settings.disclaimerSeen = true
                dialog?.cancel()
            }
            .setNegativeButton(no) { dialog, _ ->
                // close the dialog box, then the app
                dialog?.cancel()
                activity.finish()
                Process.killProcess(Process.myPid())
                System.exit(0)
            }
        builder.create().show()
    }
}
