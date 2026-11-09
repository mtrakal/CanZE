package lu.fisch.canze.data.settings

import android.content.Context
import lu.fisch.canze.R
import lu.fisch.canze.domain.settings.AppConstants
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
        Menu(AppConstants.MENU_MAIN, R.string.menu_Main, ScreenCatalog.mainMenu),
        Menu(AppConstants.MENU_TECHNICAL, R.string.menu_Technical, ScreenCatalog.technicalMenu),
        Menu(AppConstants.MENU_EXPERIMENTAL, R.string.menu_Experimental, ScreenCatalog.experimentalMenu),
        Menu(AppConstants.MENU_CUSTOM, R.string.menu_Custom, emptyList()),
    )

    override fun choices(): List<SettingChoice> = menus.flatMap { menu ->
        listOf(SettingChoice("-- " + context.getString(menu.title) + " --", StartupScreens.MENU_PREFIX + menu.id)) +
            menu.screens.mapNotNull { id -> ScreenCatalog.find(id)?.let { SettingChoice(it.label(), id.toString()) } }
    }

    override fun menuOf(screenId: Int): Int? = menus.lastOrNull { screenId in it.screens }?.id

    private class Menu(val id: Int, val title: Int, val screens: List<Int>)
}
