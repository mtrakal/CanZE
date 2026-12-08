package lu.fisch.canze.domain.settings

/**
 * The colour theme of the app (Settings > Theme), stored by its [key], never by a position.
 *
 * - [SYSTEM], [LIGHT], [DARK]: the CanZE palettes; [SYSTEM] follows the system dark setting.
 * - [DYNAMIC] (Material You): the Material colour roles come from the wallpaper
 *   (`dynamicLightColorScheme` / `dynamicDarkColorScheme`), light or dark as the system is. It needs
 *   Android 12 (API 31). Below that the option is not offered ([available]) and a stored
 *   [DYNAMIC] behaves as [SYSTEM] ([usesDynamicColor] is false).
 */
enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    DARK("dark"),
    LIGHT("light"),
    DYNAMIC("dynamic"),
    ;

    /**
     * The night mode the activity forces on its configuration, which gives the Compose theme its
     * dark/light flag: true dark, false light, null as the system is ([SYSTEM], [DYNAMIC]).
     */
    val forcedNight: Boolean?
        get() = when (this) {
            DARK -> true
            LIGHT -> false
            SYSTEM, DYNAMIC -> null
        }

    /** The colours come from the wallpaper on this Android version ([sdkInt]). */
    fun usesDynamicColor(sdkInt: Int): Boolean = this == DYNAMIC && sdkInt >= DYNAMIC_COLOR_MIN_SDK

    companion object {
        /** The night modes the former `displayTheme` stored (`AppCompatDelegate.MODE_NIGHT_*`). */
        const val OLD_NIGHT_FOLLOW_SYSTEM = -1
        const val OLD_NIGHT_NO = 1
        const val OLD_NIGHT_YES = 2

        /** Android 12: the first with `dynamicColorScheme`. */
        const val DYNAMIC_COLOR_MIN_SDK = 31

        val DEFAULT = SYSTEM

        /** The mode with this [key]; null for none or an unknown one. */
        fun fromKey(key: String?): ThemeMode? = entries.firstOrNull { it.key == key }

        /** The modes the settings offer on this Android version, in the order of the list. */
        fun available(sdkInt: Int): List<ThemeMode> = entries.filter { it != DYNAMIC || sdkInt >= DYNAMIC_COLOR_MIN_SDK }

        /**
         * The mode the former `displayTheme` stored: an `AppCompatDelegate` night mode, or (very old
         * versions) a boolean, true meaning dark.
         */
        fun fromOldDisplayTheme(stored: Any?): ThemeMode = when (stored) {
            OLD_NIGHT_YES, true -> DARK
            OLD_NIGHT_NO -> LIGHT
            else -> SYSTEM
        }
    }
}
