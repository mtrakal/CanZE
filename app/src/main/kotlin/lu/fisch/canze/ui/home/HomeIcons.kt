package lu.fisch.canze.ui.home

import androidx.annotation.DrawableRes
import lu.fisch.canze.R
import lu.fisch.canze.domain.home.HomeTab

/** The icon of the main menu app bar per tab (the custom tab keeps the icon of the tab before). */
object HomeIcons {
    @DrawableRes
    fun forTab(tab: HomeTab, @DrawableRes current: Int): Int = when (tab) {
        HomeTab.MAIN -> R.mipmap.ic_launcher
        HomeTab.TECHNICAL -> R.drawable.fragment_technical
        HomeTab.EXPERIMENTAL -> R.drawable.fragment_experimental
        HomeTab.CUSTOM -> current
    }
}
