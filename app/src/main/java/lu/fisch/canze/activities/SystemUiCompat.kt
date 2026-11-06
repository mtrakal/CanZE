package lu.fisch.canze.activities

import android.content.res.Configuration
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.OnApplyWindowInsetsListener
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

internal object SystemUiCompat {
    /**
     * Applies safe system bars with automatic light/dark status bar detection based on current theme.
     */
    fun applySafeSystemBars(activity: AppCompatActivity) {
        val isLightMode = isLightTheme(activity)
        applySafeSystemBars(activity, isLightMode)
    }

    /**
     * Applies safe system bars with explicit light/dark status bar setting.
     *
     * @param activity Activity to apply insets to
     * @param isLight True for light status bar (dark icons), false for dark status bar (light icons)
     */
    fun applySafeSystemBars(activity: AppCompatActivity, isLight: Boolean) {
        ViewCompat.setOnApplyWindowInsetsListener(
            activity.window.decorView,
            object : OnApplyWindowInsetsListener {
                override fun onApplyWindowInsets(v: View, insets: WindowInsetsCompat): WindowInsetsCompat {
                    val bars = insets.getInsets(
                        WindowInsetsCompat.Type.systemBars()
                            or WindowInsetsCompat.Type.displayCutout(),
                    )
                    WindowCompat.getInsetsController(activity.window, activity.window.decorView).isAppearanceLightStatusBars = isLight
                    v.setPadding(
                        bars.left,
                        bars.top,
                        bars.right,
                        bars.bottom,
                    )
                    return WindowInsetsCompat.CONSUMED
                }
            },
        )
        // Keep content below status/navigation bars for legacy screens.
        WindowCompat.setDecorFitsSystemWindows(activity.window, true)
    }

    /**
     * Detects if the current theme is light or dark mode.
     *
     * @param activity Activity to check theme for
     * @return True if light theme, false if dark theme
     */
    private fun isLightTheme(activity: AppCompatActivity): Boolean {
        val nightModeFlags = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return nightModeFlags == Configuration.UI_MODE_NIGHT_NO
    }
}
