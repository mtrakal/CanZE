package lu.fisch.canze.domain.settings

/** Application-wide constants that used to live in the `MainActivity` companion: names, toast levels, menus. */
object AppConstants {
    const val TAG: String = "CanZE"

    // SPP UUID service
    // private static final UUID MY_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    const val PREFERENCES_FILE: String = "lu.fisch.canze.settings"
    const val DATA_FILE: String = "lu.fisch.canze.data"

    const val STORAGE_IS_AVAILABLE: Boolean = true

    // The lower the toast level is set, the fewer messages come through (TOAST_NONE is the highest prio)
    const val TOAST_NONE: Short = 0
    const val TOAST_ELM: Short = 1
    const val TOAST_ELMCAR: Short = 2

    // Menus
    const val MENU_MAIN: Int = 0
    const val MENU_TECHNICAL: Int = 1
    const val MENU_EXPERIMENTAL: Int = 2
    const val MENU_CUSTOM: Int = 3
}
