package lu.fisch.canze.data.settings

import android.content.Context
import lu.fisch.canze.R
import lu.fisch.canze.classes.ActivityRegistry
import lu.fisch.canze.domain.settings.AppConstants
import lu.fisch.canze.domain.settings.SettingChoice
import lu.fisch.canze.domain.settings.StartupScreens

/**
 * [StartupScreens] from the main menu tabs and the screens `ActivityRegistry` lists for them
 * (`ACTIVITIES_MAIN`, `…_TECHNICAL`, `…_EXPERIMENTAL`; the custom tab has no fixed screens).
 */
class RegistryStartupScreens(context: Context, private val registry: () -> ActivityRegistry = { ActivityRegistry.instance }) : StartupScreens {
    private val context = context.applicationContext

    private val menus = listOf(
        Menu(AppConstants.MENU_MAIN, R.string.menu_Main, ActivityRegistry.ACTIVITIES_MAIN.toList()),
        Menu(AppConstants.MENU_TECHNICAL, R.string.menu_Technical, ActivityRegistry.ACTIVITIES_TECHNICAL.toList()),
        Menu(AppConstants.MENU_EXPERIMENTAL, R.string.menu_Experimental, ActivityRegistry.ACTIVITIES_EXPERIMENTAL.toList()),
        Menu(AppConstants.MENU_CUSTOM, R.string.menu_Custom, emptyList()),
    )

    override fun choices(): List<SettingChoice> = menus.flatMap { menu ->
        listOf(SettingChoice("-- " + context.getString(menu.title) + " --", StartupScreens.MENU_PREFIX + menu.id)) +
            menu.screens.mapNotNull { id -> registry().getById(id)?.let { SettingChoice(it.title, id.toString()) } }
    }

    override fun menuOf(screenId: Int): Int? = menus.lastOrNull { screenId in it.screens }?.id

    private class Menu(val id: Int, val title: Int, val screens: List<Int>)
}
