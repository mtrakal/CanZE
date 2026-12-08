package lu.fisch.canze.domain.home

/**
 * The tabs of the main menu, in the order they are shown. The [key] is what the settings store
 * (the startup tab); it never changes, whatever the order or the names of the entries.
 */
enum class HomeTab(val key: String) {
    MAIN("main"),
    TECHNICAL("technical"),
    EXPERIMENTAL("experimental"),
    CUSTOM("custom"),
    ;

    companion object {
        /** The tab stored as [key]; null for none or an unknown key. */
        fun fromKey(key: String?): HomeTab? = entries.firstOrNull { it.key == key }
    }
}
