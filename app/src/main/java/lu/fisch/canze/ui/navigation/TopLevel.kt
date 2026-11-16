package lu.fisch.canze.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import lu.fisch.canze.R

/**
 * The destinations of the navigation bar (rail on a wide window) of the modern style (plan 4, AD.2):
 * the home tiles and the first screen of the four main groups. Other screens open from the tiles.
 */
enum class TopLevel(val screen: Screen, @StringRes val title: Int, @DrawableRes val icon: Int) {
    HOME(Screen.Home, R.string.nav_home, R.drawable.ic_nav_home),
    DRIVING(Screen.Driving, R.string.button_Driving, R.drawable.ic_nav_driving),
    BATTERY(Screen.Battery, R.string.button_Battery, R.drawable.ic_nav_battery),
    CHARGING(Screen.Charging, R.string.button_Charging, R.drawable.ic_nav_charging),
    RANGE(Screen.Range, R.string.button_Range, R.drawable.ic_nav_range),
    ;

    /** The back stack after a tap on this item: the home screen, with this screen on top unless it is home. */
    val backStack: List<Screen> get() = if (this == HOME) listOf(Screen.Home) else listOf(Screen.Home, screen)

    companion object {
        /**
         * The item the bar shows as selected, or null when a nested screen is open and the bar is hidden:
         * the stack is a top-level screen, alone or on top of home.
         */
        fun of(backStack: List<NavKey>): TopLevel? {
            val top = entries.firstOrNull { it.screen == backStack.lastOrNull() } ?: return null
            val onHome = backStack.size <= 2 && backStack.dropLast(1).all { key -> key == Screen.Home }
            return top.takeIf { onHome }
        }
    }
}
