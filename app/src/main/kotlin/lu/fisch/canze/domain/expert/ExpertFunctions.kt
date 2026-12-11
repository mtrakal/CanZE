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
    )

    /** Every function, in the order of the screen. */
    val all: List<ExpertFunction> = listOf(TCU_SERVICES, R_LINK_PROJECTION)

    fun find(key: String): ExpertFunction? = all.firstOrNull { it.key == key }

    const val CHARGE_INHIBITION = "charge_inhibition"
    const val ANDROID_AUTO = "android_auto"
    const val MIRRORLINK = "mirrorlink"
    private const val DEACTIVATED = 1
    private const val ACTIVATED = 2

    private fun service(key: String, byte: Int, offset: Int) = ExpertField(key, ConfigBits(byte, offset, 2), SERVICE_STATES)
}
