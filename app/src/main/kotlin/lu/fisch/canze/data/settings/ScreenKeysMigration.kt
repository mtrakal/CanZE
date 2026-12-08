package lu.fisch.canze.data.settings

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import lu.fisch.canze.domain.home.HomeTab
import lu.fisch.canze.domain.settings.SettingKeys
import lu.fisch.canze.ui.navigation.CustomTabSelection
import lu.fisch.canze.ui.navigation.ScreenCatalog

/**
 * Moves the screens in the settings from numbers to the keys of [ScreenCatalog], once (the old keys
 * are deleted): the startup screen (`displayStartupActivity`, an id), the custom tab
 * (`buttonC0…13`, each a position in the screens sorted by title) and the startup tab
 * (`displayStartupMenu`, the position of the tab; or "m" + position as the value of the startup
 * screen) which becomes the key of a [HomeTab]. Runs after [OldSettingsMigration], which may still
 * produce the old startup keys.
 *
 * [labelOf] gives the title the menus showed for a title resource: upper case, in the app language.
 * The positions are resolved as the old `CustomTabSelection` did, so they need the same titles.
 */
class ScreenKeysMigration(private val labelOf: (titleRes: Int) -> String) : DataMigration<Preferences> {

    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        oldNames.any { currentData.setting(it) != null } || oldTabValue(currentData) != null

    override suspend fun migrate(currentData: Preferences): Preferences {
        val settings = currentData.toMutablePreferences()

        val startupId = currentData.setting(OLD_STARTUP_ACTIVITY) as? Int
        val startupKey = startupId?.let { OLD_IDS.getOrNull(it) }
        if (startupKey != null && currentData.setting(SettingKeys.startupScreen.name) == null) {
            settings.putSetting(SettingKeys.startupScreen, startupKey)
        }

        // the tab: an old position, or the "m<position>" an early version stored as the startup screen
        val tabValue = oldTabValue(currentData)
        val tabOfScreenValue = tabValue?.let { OLD_MENUS.getOrNull(it.substring(1).toInt()) }
        if (tabValue != null) settings.removeSetting(SettingKeys.startupScreen.name)
        val tab = (currentData.setting(OLD_STARTUP_MENU) as? Int)?.let { OLD_MENUS.getOrNull(it) } ?: tabOfScreenValue
        if (tab != null && currentData.setting(SettingKeys.startupTab.name) == null) {
            settings.putSetting(SettingKeys.startupTab, tab.key)
        }

        if (currentData.setting(SettingKeys.customScreens.name) == null) {
            val keys = customKeys(currentData)
            if (keys.isNotEmpty()) settings.putSetting(SettingKeys.customScreens, keys.joinToString(","))
        }

        oldNames.forEach { settings.removeSetting(it) }
        return settings.toPreferences()
    }

    override suspend fun cleanUp() = Unit

    /** The startup screen value if it is an old choice value of a tab ("m" + position); null for any other. */
    private fun oldTabValue(data: Preferences): String? =
        (data.setting(SettingKeys.startupScreen.name) as? String)?.takeIf { OLD_TAB_VALUE.matches(it) }

    /** What `CustomTabSelection.loadSelection` made of `buttonC0…13`: positions in the screens sorted by title. */
    private fun customKeys(data: Preferences): List<String> {
        val byTitle = OLD_IDS.mapNotNull { ScreenCatalog.find(it) }.sortedWith(compareBy { labelOf(it.title) })
        return OLD_BUTTONS.mapNotNull { name ->
            val position = (data.setting(name) as? Int) ?: -1
            if (position == -1) null else byTitle.getOrNull(position)?.key
        }.take(CustomTabSelection.MAX_BUTTONS)
    }

    companion object {
        /** The former startup screen setting: an id from [OLD_IDS]. */
        const val OLD_STARTUP_ACTIVITY = "displayStartupActivity"

        /** The former custom tab settings `buttonC0` … `buttonC13`. */
        private val OLD_BUTTONS = (0 until 14).map { "buttonC$it" }

        /** The former startup tab setting: the position of the tab in [OLD_MENUS]. */
        const val OLD_STARTUP_MENU = "displayStartupMenu"

        /** The tabs by their former position (main = 0 … custom = 3). */
        val OLD_MENUS: List<HomeTab> = listOf(HomeTab.MAIN, HomeTab.TECHNICAL, HomeTab.EXPERIMENTAL, HomeTab.CUSTOM)

        private val OLD_TAB_VALUE = Regex("m[0-9]{1,9}")

        private val oldNames = listOf(OLD_STARTUP_ACTIVITY, OLD_STARTUP_MENU) + OLD_BUTTONS

        /** The keys of the screens by their former id (the index): `ACTIVITY_CONSUMPTION` = 0 … `ACTIVITY_FIELD_TEST` = 23. */
        val OLD_IDS: List<String> = listOf(
            "consumption",
            "charging",
            "battery",
            "driving",
            "climate",
            "braking",
            "average_speed",
            "charging_tech",
            "dtc_readout",
            "charging_graphs",
            "firmware",
            "charging_prediction",
            "elm_testing",
            "charging_history",
            "aux_battery",
            "leak_currents",
            "tires",
            "voltage_heatmap",
            "temperature_heatmap",
            "range",
            "all_data",
            "dash",
            "research",
            "field_test",
        )
    }
}
