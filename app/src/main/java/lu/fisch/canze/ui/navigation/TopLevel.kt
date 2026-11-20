package lu.fisch.canze.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import lu.fisch.canze.R

/**
 * The destinations of the navigation bar (rail on a wide window) of the modern style (plan 4, AD.2):
 * the home tiles and the first screen of the four main groups. They are the pages of the main menu
 * (swipe between them, AD.3); other screens open from the tiles on top of it.
 */
enum class TopLevel(val screen: Screen, @StringRes val title: Int, @DrawableRes val icon: Int) {
    HOME(Screen.Home, R.string.nav_home, R.drawable.ic_nav_home),
    DRIVING(Screen.Driving, R.string.button_Driving, R.drawable.ic_nav_driving),
    BATTERY(Screen.Battery, R.string.button_Battery, R.drawable.ic_nav_battery),
    CHARGING(Screen.Charging, R.string.button_Charging, R.drawable.ic_nav_charging),
    RANGE(Screen.Range, R.string.button_Range, R.drawable.ic_nav_range),
    ;

    companion object {
        /** The top-level destination of [screen], null for any other screen. */
        fun of(screen: NavKey?): TopLevel? = entries.firstOrNull { it.screen == screen }

        /**
         * The item the bar shows as selected: the pager [page] while the main menu is visible, that is the only
         * entry of [backStack] or the list a screen is shown [besideList] (plan 4, AD.5); null (bar hidden) while
         * a screen covers it.
         */
        fun selected(backStack: List<NavKey>, page: Int, besideList: Boolean = false): TopLevel? {
            val menuShown = backStack.firstOrNull() == Screen.Home && (backStack.size == 1 || besideList)
            return if (menuShown) entries.getOrNull(page) else null
        }
    }
}
