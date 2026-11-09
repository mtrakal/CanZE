package lu.fisch.canze.ui.home

import androidx.annotation.DrawableRes
import lu.fisch.canze.R

/** The tabs of the main menu, by position. */
object HomePages {
    const val MAIN = 0
    const val TECHNICAL = 1
    const val EXPERIMENTAL = 2
    const val CUSTOM = 3
}

/** The icon of the main menu app bar per tab (the custom tab keeps the icon of the tab before). */
object HomeIcons {
    @DrawableRes
    fun forPage(page: Int, @DrawableRes current: Int): Int = when (page) {
        HomePages.MAIN -> R.mipmap.ic_launcher
        HomePages.TECHNICAL -> R.drawable.fragment_technical
        HomePages.EXPERIMENTAL -> R.drawable.fragment_experimental
        else -> current
    }
}
