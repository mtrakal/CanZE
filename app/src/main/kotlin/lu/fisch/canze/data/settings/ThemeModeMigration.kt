package lu.fisch.canze.data.settings

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import lu.fisch.canze.domain.settings.SettingKeys
import lu.fisch.canze.domain.settings.ThemeMode

/**
 * Moves the theme from a number to a [ThemeMode] key, once (the old key is deleted): `displayTheme`
 * held an `AppCompatDelegate` night mode (-1 follow system, 1 light, 2 dark) or, in very old
 * versions, a boolean (true: dark). Runs after [OldSettingsMigration], which may still produce the
 * old key. A theme already stored under the new key wins.
 */
class ThemeModeMigration : DataMigration<Preferences> {

    override suspend fun shouldMigrate(currentData: Preferences): Boolean = currentData.setting(OLD_DISPLAY_THEME) != null

    override suspend fun migrate(currentData: Preferences): Preferences {
        val settings = currentData.toMutablePreferences()
        if (currentData.setting(SettingKeys.themeMode.name) == null) {
            settings.putSetting(SettingKeys.themeMode, ThemeMode.fromOldDisplayTheme(currentData.setting(OLD_DISPLAY_THEME)).key)
        }
        settings.removeSetting(OLD_DISPLAY_THEME)
        return settings.toPreferences()
    }

    override suspend fun cleanUp() = Unit

    companion object {
        /** The former theme setting. */
        const val OLD_DISPLAY_THEME = "displayTheme"
    }
}
