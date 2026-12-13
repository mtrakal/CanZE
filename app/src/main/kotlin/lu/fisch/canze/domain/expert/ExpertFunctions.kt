package lu.fisch.canze.domain.expert

import lu.fisch.canze.domain.obd.EcuAddress

/**
 * The functions of the expert mode. Byte and bit positions come from the DDT4All ECU definitions
 * named at each function; check a new one against them (and their DDT4All screen) before adding it.
 */
object ExpertFunctions {

    /** The telematics unit of a ZOE phase 1 (DCM, `TCU_GEN2_V3.2`). */
    val TCU = EcuAddress("TCU", toId = 0x7ca, fromId = 0x7da)

    /** The R-Link (MFD, `MFD_v5.x`), on the multimedia CAN. */
    val R_LINK = EcuAddress("R-Link", toId = 0x747, fromId = 0x767)

    /** `EV Service Provisionning Functions configuration` (TCU_GEN2_V3.2), each service 2 bits. */
    private val SERVICE_STATES = listOf(
        ExpertOption(0, "unavailable"),
        ExpertOption(1, "deactivated"),
        ExpertOption(2, "activated"),
        ExpertOption(3, "not_used"),
    )

    /**
     * The connected services of the TCU (DID 6C6F). Only the charge inhibition can be changed: with
     * it activated the TCU may block charging (battery rental not paid), so activating it warns.
     */
    val TCU_SERVICES = ExpertFunction(
        key = "tcu_services",
        ecu = TCU,
        did = "6c6f",
        length = 5,
        fields = listOf(
            service("charging_history", 0, 0),
            service("battery_charging", 0, 2),
            service("charge_spot_booking", 0, 4),
            service("charge_spot_finder", 0, 6),
            service("plug_in_missing", 1, 0),
            service("remote_hvac", 1, 2),
            service("charging_scheduler", 1, 4),
            service("remote_charging", 1, 6),
            service("charge_spot_finder_upgrade", 2, 0),
            ExpertField(
                CHARGE_INHIBITION,
                ConfigBits(2, 2, 2),
                SERVICE_STATES.map { if (it.value == ACTIVATED) it.copy(dangerous = true) else it },
                writable = true,
            ),
            service("battery_history", 2, 4),
            service("low_battery_alert", 2, 6),
            service("internet_widget", 3, 0),
            service("fleet_probe", 3, 2),
            service("charge_spot_compatibility", 3, 4),
            service("private_charge_spot", 3, 6),
            service("live_services", 4, 4),
            service("eco_scoring", 4, 6),
        ),
        presets = listOf(ExpertPreset("charge_inhibition_off", mapOf(CHARGE_INHIBITION to DEACTIVATED))),
        versions = ExpertVersions.TCU,
    )

    private val PRESENCE = listOf(ExpertOption(0, "not_present"), ExpertOption(1, "present"))

    /**
     * The phone projection of the R-Link (DID 6C1C, one byte; `MFD_v5.x` "ECU Configuration ADAS").
     * Older R-Link software (4.x) has no Android Auto bit. Restart the R-Link afterwards (Home 5×).
     */
    val R_LINK_PROJECTION = ExpertFunction(
        key = "rlink_projection",
        ecu = R_LINK,
        did = "6c1c",
        length = 1,
        fields = listOf(
            ExpertField("siri", ConfigBits(0, 0, 1), PRESENCE, writable = true),
            ExpertField(ANDROID_AUTO, ConfigBits(0, 1, 1), PRESENCE, writable = true),
            ExpertField(MIRRORLINK, ConfigBits(0, 2, 1), PRESENCE, writable = true),
            ExpertField("mw_band", ConfigBits(0, 3, 1), PRESENCE, writable = true),
            ExpertField("lw_band", ConfigBits(0, 4, 1), PRESENCE, writable = true),
            ExpertField("assistant", ConfigBits(0, 5, 1), PRESENCE, writable = true),
        ),
        cable = ExpertCable.MULTIMEDIA,
        // the community recipe "C4": iPhone, Android Auto and the assistant of other phones, no MirrorLink
        presets = listOf(ExpertPreset("android_auto_on", mapOf("siri" to 1, ANDROID_AUTO to 1, MIRRORLINK to 0, "assistant" to 1))),
        versions = ExpertVersions.R_LINK,
    )

    /** The instrument cluster of a ZOE phase 1 (TDB, `TdB_X10_V1.12`). */
    val CLUSTER = EcuAddress("TDB", toId = 0x743, fromId = 0x763)

    private val CLUSTER_PRESENCE = listOf(ExpertOption(0, "not_present"), ExpertOption(VALUE_16, "present"))

    /**
     * A "Config Generale" byte of the cluster: DID 01xx, one byte, the values steps of 16. A wrong
     * value may log a configuration fault on the cluster, written back it is gone.
     */
    private fun cluster(key: String, did: String, options: List<ExpertOption>) = ExpertFunction(
        key = key,
        ecu = CLUSTER,
        did = did,
        length = 1,
        fields = listOf(ExpertField(key, ConfigBits(0, 0, Byte.SIZE_BITS), options, writable = true)),
        group = CLUSTER_GROUP,
        versions = ExpertVersions.CLUSTER,
    )

    private fun options(vararg keys: String) = keys.mapIndexed { i, key -> ExpertOption(i * VALUE_16, key) }

    val CLUSTER_CLOCK = cluster("cluster_clock", "0121", options("clock_off", "clock_12h", "clock_24h"))
    val CLUSTER_OUTSIDE_TEMPERATURE = cluster("cluster_outside_temperature", "0122", CLUSTER_PRESENCE)
    val CLUSTER_DISTANCE_UNIT = cluster("cluster_distance_unit", "0104", options("unit_km", "unit_miles"))
    val CLUSTER_PRESSURE_UNIT = cluster("cluster_pressure_unit", "0107", options("unit_bar", "unit_psi"))

    /** The cluster languages of `TdB_X10` ("Config Generale_Langue"); 145 on, the values are no longer steps of 16. */
    val CLUSTER_LANGUAGE = cluster(
        "cluster_language",
        "0101",
        listOf(
            0 to "fr", 16 to "en", 32 to "it", 48 to "de", 64 to "es", 80 to "nl", 96 to "pt", 112 to "tr", 128 to "pl",
            145 to "sv", 146 to "fi", 147 to "bg", 148 to "sl", 149 to "el", 150 to "ro", 151 to "hu", 152 to "sk",
            153 to "cs", 154 to "da", 155 to "et", 156 to "lv", 157 to "lt", 158 to "hr",
        ).map { (value, language) -> ExpertOption(value, "language_$language") },
    )
    val CLUSTER_BLINKER_SOUND = cluster("cluster_blinker_sound", "0116", options("sound_standard", "sound_tuned"))
    val CLUSTER_OVERSPEED = cluster("cluster_overspeed", "010f", CLUSTER_PRESENCE)

    /** Whether the cluster menu offers the rear wiper on reverse ("Essuyage lunette marche arrière"), not whether the driver turned it on. */
    val CLUSTER_REAR_WIPER = cluster("cluster_rear_wiper", "0119", CLUSTER_PRESENCE)

    /** Without TPMS the cluster no longer warns of low tyre pressure (winter wheels without sensors). */
    val CLUSTER_TPMS = cluster(
        CLUSTER_TPMS_KEY,
        "010e",
        options("tpms_off", "tpms_no_reset", "tpms_reset").map { if (it.value == 0) it.copy(dangerous = true) else it },
    )
    val CLUSTER_CRUISE = cluster("cluster_cruise", "0108", options("none", "cruise_limiter", "acc_limiter", "limiter"))
    val CLUSTER_PARK_ASSIST = cluster("cluster_park_assist", "010d", options("none", "park_front_rear", "park_rear"))

    /**
     * The service reminder of the cluster (`TdB_X10` "Config Entretien"): DID 0202 is the countdown
     * to the next service (km, days), 0201 the configured interval. Resetting it after a service
     * copies the interval into the countdown, as the dealer tool does.
     */
    val SERVICE_REMINDER = ExpertFunction(
        key = "service_reminder",
        ecu = CLUSTER,
        did = "0202",
        length = 4,
        fields = listOf(
            ExpertField("service_km", ConfigBits(0, 0, SERVICE_BITS), emptyList(), writable = true),
            ExpertField("service_days", ConfigBits(2, 0, SERVICE_BITS), emptyList(), writable = true),
        ),
        presets = listOf(ExpertPreset("service_reset", fromDid = "0201")),
        versions = ExpertVersions.CLUSTER,
    )

    /** The vehicle controller of a ZOE phase 1 (EVC, `EVC_3180_RH1_900_V2.1`). */
    val EVC = EcuAddress("EVC", toId = 0x7e4, fromId = 0x7ec)

    /**
     * A running time counter of the electric water pump (WEP, 32 bits signed). The EVC logs DTC 0463
     * ("check electric system") when they pass its limit; after a pump replacement they go back to 0.
     */
    private fun waterPump(key: String, did: String) = ExpertFunction(
        key = key,
        ecu = EVC,
        did = did,
        length = WATER_PUMP_BYTES,
        fields = listOf(ExpertField(key, ConfigBits(0, 0, WATER_PUMP_BYTES * Byte.SIZE_BITS), emptyList(), writable = true)),
        presets = listOf(ExpertPreset(WATER_PUMP_RESET, mapOf(key to 0))),
        group = WATER_PUMP_GROUP,
        versions = ExpertVersions.EVC,
    )

    val WATER_PUMP_LOW = waterPump("water_pump_low", "3349")
    val WATER_PUMP_MIDDLE = waterPump("water_pump_middle", "334a")
    val WATER_PUMP_HIGH = waterPump("water_pump_high", "334b")

    /** Every function, in the order of the screen. */
    val all: List<ExpertFunction> = listOf(
        TCU_SERVICES,
        R_LINK_PROJECTION,
        CLUSTER_CLOCK,
        CLUSTER_OUTSIDE_TEMPERATURE,
        CLUSTER_DISTANCE_UNIT,
        CLUSTER_PRESSURE_UNIT,
        CLUSTER_LANGUAGE,
        CLUSTER_BLINKER_SOUND,
        CLUSTER_OVERSPEED,
        CLUSTER_REAR_WIPER,
        CLUSTER_TPMS,
        CLUSTER_CRUISE,
        CLUSTER_PARK_ASSIST,
        SERVICE_REMINDER,
        WATER_PUMP_LOW,
        WATER_PUMP_MIDDLE,
        WATER_PUMP_HIGH,
    )

    fun find(key: String): ExpertFunction? = all.firstOrNull { it.key == key }

    const val CHARGE_INHIBITION = "charge_inhibition"
    const val ANDROID_AUTO = "android_auto"
    const val MIRRORLINK = "mirrorlink"
    const val CLUSTER_TPMS_KEY = "cluster_tpms"
    const val CLUSTER_GROUP = "cluster"
    private const val VALUE_16 = 16
    private const val SERVICE_BITS = 16
    private const val WATER_PUMP_BYTES = 4
    const val WATER_PUMP_GROUP = "water_pump"
    const val WATER_PUMP_RESET = "water_pump_reset"
    private const val DEACTIVATED = 1
    private const val ACTIVATED = 2

    private fun service(key: String, byte: Int, offset: Int) = ExpertField(key, ConfigBits(byte, offset, 2), SERVICE_STATES)
}
