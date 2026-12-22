package lu.fisch.canze.domain.home

/**
 * A tile of the modern home screen (canvas export, chapter 2): a group of screens by their
 * `ScreenCatalog` keys, in the order of the tiles. Every key is in exactly one group; a group with
 * one screen opens it directly, the others open a list. [key] is stable text, never change it.
 */
enum class HomeGroup(val key: String, val screenKeys: List<String>) {
    DRIVING("driving", listOf("driving", "consumption", "braking", "average_speed")),
    BATTERY("battery", listOf("battery", "voltage_heatmap", "temperature_heatmap", "aux_battery", "leak_currents")),
    CHARGING("charging", listOf("charging", "charging_tech", "charging_graphs", "charging_history", "charging_prediction")),
    RANGE("range", listOf("range")),
    CLIMATE("climate", listOf("climate")),
    TIRES("tires", listOf("tires")),
    DIAGNOSTICS("diagnostics", listOf("dtc_readout", "firmware", "elm_testing")),
    EXPERT("expert", listOf("all_data", "dash", "research", "field_test", "expert_mode", "service_reports", "ddt", "bus_recorder")),
    ;

    /** One screen: the tile opens it without a list. */
    val opensDirectly: Boolean get() = screenKeys.size == 1

    companion object {
        /** The group of the screen stored as [screenKey]; null for a key no group has. */
        fun of(screenKey: String): HomeGroup? = entries.firstOrNull { screenKey in it.screenKeys }
    }
}
