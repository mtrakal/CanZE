package lu.fisch.canze.data.settings

import android.content.Context
import lu.fisch.canze.R
import lu.fisch.canze.domain.home.HomeTab
import lu.fisch.canze.domain.settings.SettingChoice
import lu.fisch.canze.domain.settings.StartupScreens
import lu.fisch.canze.ui.navigation.ScreenCatalog

/**
 * [StartupScreens] from the main menu tabs and the screens [ScreenCatalog] lists for them
 * (`mainMenu`, `technicalMenu`, `experimentalMenu`; the custom tab has no fixed screens).
 */
class CatalogStartupScreens(context: Context) : StartupScreens {
    private val context = context.applicationContext

    private val menus = listOf(
        Menu(HomeTab.MAIN, R.string.menu_Main, ScreenCatalog.mainMenu),
        Menu(HomeTab.TECHNICAL, R.string.menu_Technical, ScreenCatalog.technicalMenu),
        Menu(HomeTab.EXPERIMENTAL, R.string.menu_Experimental, ScreenCatalog.experimentalMenu),
        Menu(HomeTab.CUSTOM, R.string.menu_Custom, emptyList()),
    )

    override fun choices(): List<SettingChoice> = menus.flatMap { menu ->
        listOf(SettingChoice("-- " + context.getString(menu.title) + " --", StartupScreens.valueOf(menu.tab))) +
            menu.screens.mapNotNull { key -> ScreenCatalog.find(key)?.let { SettingChoice(it.label(), key) } }
    }

    override fun menuOf(screenKey: String): HomeTab? = menus.lastOrNull { screenKey in it.screens }?.tab

    private class Menu(val tab: HomeTab, val title: Int, val screens: List<String>)
}
