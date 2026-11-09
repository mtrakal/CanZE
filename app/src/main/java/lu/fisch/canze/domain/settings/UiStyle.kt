package lu.fisch.canze.domain.settings

/**
 * The screen style of the app (Settings > Display > UI style), stored by its [key], never by a position.
 *
 * - [CLASSIC]: the screens as before the redesign.
 * - [MODERN]: the redesigned screens (the default).
 */
enum class UiStyle(val key: String) {
    CLASSIC("classic"),
    MODERN("modern"),
    ;

    companion object {
        val DEFAULT = MODERN

        /** The style with this [key]; null for none or an unknown one. */
        fun fromKey(key: String?): UiStyle? = entries.firstOrNull { it.key == key }
    }
}
