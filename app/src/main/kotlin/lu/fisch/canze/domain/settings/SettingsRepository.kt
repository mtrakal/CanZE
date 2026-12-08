package lu.fisch.canze.domain.settings

import kotlinx.coroutines.flow.Flow
import lu.fisch.canze.domain.driving.TripStart
import lu.fisch.canze.domain.driving.eco.EcoThresholds
import lu.fisch.canze.domain.home.HomeTab

/**
 * Access to the stored settings, the only one: nothing else reads or writes them.
 *
 * Reads are synchronous (the poller and the settings load need them so) and see every
 * [edit] at once; Compose screens observe [settings].
 */
interface SettingsRepository {

    /** The stored value; null when nothing (or a value of another type) is stored under the key. */
    operator fun <T : Any> get(key: SettingKey<T>): T?

    /** Changes settings together, like a `SharedPreferences` editor with `apply`: visible at once, written in the background. */
    fun edit(block: SettingsEditor.() -> Unit)

    /** [load], again after each change. */
    val settings: Flow<AppSettings>

    fun load(): AppSettings

    /** The app version the settings were last used with; "" when unknown. */
    var appVersion: String

    /** The disclaimer was accepted. */
    var disclaimerSeen: Boolean

    /** The colour theme; [ThemeMode.DEFAULT] when none (or an unknown one) is stored. */
    val themeMode: ThemeMode

    /** The screen style; [UiStyle.DEFAULT] when none (or an unknown one) is stored. */
    val uiStyle: UiStyle

    /** The main menu tab to open at start; null for none. */
    val startupTab: HomeTab?

    /** The screen to open at start (`ScreenCatalog` key); null for none. */
    val startupScreen: String?

    /** Driving screen: the odometer at the destination; 0 when none was set. */
    var destinationOdometer: Float

    /** Driving screen: where the trip consumption starts. */
    var tripStart: TripStart

    /** The eco limits of the driving screen, read through [EcoThresholds.coerced]; the defaults for none. */
    val ecoThresholds: EcoThresholds

    /** The windshield mirror of the driving HUD, remembered across launches; false when none is stored. */
    var hudMirror: Boolean
}

/** The changes of one [SettingsRepository.edit]. */
interface SettingsEditor {
    operator fun <T : Any> set(key: SettingKey<T>, value: T)

    fun remove(key: SettingKey<*>)

    /** Removes all settings ("Clear cached data"). */
    fun clear()
}
