package lu.fisch.canze.domain.messages

/**
 * Who a message is for. The "toast level" setting shows the messages up to its level, so ALWAYS
 * messages are always shown. [value] is what the settings store (`displayToastLevel`): explicit
 * and stable, not the position in this enum.
 */
enum class MessageLevel(val value: Int) {
    /** For everybody. */
    ALWAYS(0),

    /** Also for the user of a dongle. */
    DONGLE(1),

    /** Everything, also what concerns the car. */
    DONGLE_AND_CAR(2),
    ;

    /** The toast level setting [setting] lets this message through: the lower the setting, the fewer messages. */
    fun isShownAt(setting: MessageLevel): Boolean = value <= setting.value

    companion object {
        /** The toast level of a fresh install and of an unknown stored value. */
        val DEFAULT = DONGLE

        /** The level stored as [value]; null when no level has it. */
        fun fromValue(value: Int?): MessageLevel? = entries.firstOrNull { it.value == value }
    }
}
