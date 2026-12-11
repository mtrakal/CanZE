package lu.fisch.canze.ui.expert

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.domain.expert.ExpertField
import lu.fisch.canze.domain.expert.ExpertFunctions
import lu.fisch.canze.domain.expert.ExpertOption

/* The texts of the expert mode: every key of [ExpertFunctions] (function, field, option, preset) has one. */

@Composable
internal fun optionText(option: ExpertOption): String = stringResource(label(option.key))

/** The option text of [value], the number for a field without options, "" for none. */
@Composable
internal fun valueText(field: ExpertField, value: Int?): String {
    val option = field.options.firstOrNull { it.value == value }
    return if (option != null) optionText(option) else value?.toString().orEmpty()
}

internal fun hexId(id: Int): String = Integer.toHexString(id).uppercase(Locale.ROOT)

/** The text of a function, field, option or preset key; the key itself is shown by no one. */
@StringRes
internal fun label(key: String): Int = LABELS[key] ?: R.string.expert_not_read

@StringRes
internal fun dangerText(key: String): Int = DANGER_TEXTS[key] ?: R.string.expert_warning

internal val FUNCTION_TEXTS = mapOf(
    ExpertFunctions.TCU_SERVICES.key to R.string.expert_fn_tcu_services_text,
    ExpertFunctions.R_LINK_PROJECTION.key to R.string.expert_fn_rlink_projection_text,
    ExpertFunctions.SERVICE_REMINDER.key to R.string.expert_fn_service_reminder_text,
)

private val DANGER_TEXTS = mapOf(
    ExpertFunctions.CHARGE_INHIBITION to R.string.expert_danger_charge_inhibition,
    ExpertFunctions.CLUSTER_TPMS_KEY to R.string.expert_danger_cluster_tpms,
)

/** The texts of the function groups ([lu.fisch.canze.domain.expert.ExpertFunction.group]). */
internal val GROUP_TEXTS = mapOf(
    ExpertFunctions.CLUSTER_GROUP to R.string.expert_group_cluster_text,
    ExpertFunctions.WATER_PUMP_GROUP to R.string.expert_group_water_pump_text,
)

private val LABELS: Map<String, Int> = mapOf(
    "tcu_services" to R.string.expert_fn_tcu_services,
    "rlink_projection" to R.string.expert_fn_rlink_projection,
    "charge_inhibition_off" to R.string.expert_preset_charge_inhibition_off,
    "android_auto_on" to R.string.expert_preset_android_auto_on,
    "unavailable" to R.string.expert_option_unavailable,
    "deactivated" to R.string.expert_option_deactivated,
    "activated" to R.string.expert_option_activated,
    "not_used" to R.string.expert_option_not_used,
    "not_present" to R.string.expert_option_not_present,
    "present" to R.string.expert_option_present,
    "charging_history" to R.string.expert_field_charging_history,
    "battery_charging" to R.string.expert_field_battery_charging,
    "charge_spot_booking" to R.string.expert_field_charge_spot_booking,
    "charge_spot_finder" to R.string.expert_field_charge_spot_finder,
    "plug_in_missing" to R.string.expert_field_plug_in_missing,
    "remote_hvac" to R.string.expert_field_remote_hvac,
    "charging_scheduler" to R.string.expert_field_charging_scheduler,
    "remote_charging" to R.string.expert_field_remote_charging,
    "charge_spot_finder_upgrade" to R.string.expert_field_charge_spot_finder_upgrade,
    "charge_inhibition" to R.string.expert_field_charge_inhibition,
    "battery_history" to R.string.expert_field_battery_history,
    "low_battery_alert" to R.string.expert_field_low_battery_alert,
    "internet_widget" to R.string.expert_field_internet_widget,
    "fleet_probe" to R.string.expert_field_fleet_probe,
    "charge_spot_compatibility" to R.string.expert_field_charge_spot_compatibility,
    "private_charge_spot" to R.string.expert_field_private_charge_spot,
    "live_services" to R.string.expert_field_live_services,
    "eco_scoring" to R.string.expert_field_eco_scoring,
    "siri" to R.string.expert_field_siri,
    "android_auto" to R.string.expert_field_android_auto,
    "mirrorlink" to R.string.expert_field_mirrorlink,
    "mw_band" to R.string.expert_field_mw_band,
    "lw_band" to R.string.expert_field_lw_band,
    "assistant" to R.string.expert_field_assistant,
    "cluster" to R.string.expert_group_cluster,
    "service_reminder" to R.string.expert_fn_service_reminder,
    "service_km" to R.string.expert_field_service_km,
    "service_days" to R.string.expert_field_service_days,
    "service_reset" to R.string.expert_preset_service_reset,
    "water_pump" to R.string.expert_group_water_pump,
    "water_pump_low" to R.string.expert_fn_water_pump_low,
    "water_pump_middle" to R.string.expert_fn_water_pump_middle,
    "water_pump_high" to R.string.expert_fn_water_pump_high,
    "water_pump_reset" to R.string.expert_preset_water_pump_reset,
    "cluster_clock" to R.string.expert_fn_cluster_clock,
    "cluster_outside_temperature" to R.string.expert_fn_cluster_outside_temperature,
    "cluster_distance_unit" to R.string.expert_fn_cluster_distance_unit,
    "cluster_pressure_unit" to R.string.expert_fn_cluster_pressure_unit,
    "cluster_language" to R.string.expert_fn_cluster_language,
    "cluster_blinker_sound" to R.string.expert_fn_cluster_blinker_sound,
    "cluster_overspeed" to R.string.expert_fn_cluster_overspeed,
    "cluster_rear_wiper" to R.string.expert_fn_cluster_rear_wiper,
    "cluster_tpms" to R.string.expert_fn_cluster_tpms,
    "cluster_cruise" to R.string.expert_fn_cluster_cruise,
    "cluster_park_assist" to R.string.expert_fn_cluster_park_assist,
    "clock_off" to R.string.expert_option_clock_off,
    "clock_12h" to R.string.expert_option_clock_12h,
    "clock_24h" to R.string.expert_option_clock_24h,
    "unit_km" to R.string.expert_option_unit_km,
    "unit_miles" to R.string.expert_option_unit_miles,
    "unit_bar" to R.string.expert_option_unit_bar,
    "unit_psi" to R.string.expert_option_unit_psi,
    "sound_standard" to R.string.expert_option_sound_standard,
    "sound_tuned" to R.string.expert_option_sound_tuned,
    "tpms_off" to R.string.expert_option_tpms_off,
    "tpms_no_reset" to R.string.expert_option_tpms_no_reset,
    "tpms_reset" to R.string.expert_option_tpms_reset,
    "none" to R.string.expert_option_none,
    "cruise_limiter" to R.string.expert_option_cruise_limiter,
    "acc_limiter" to R.string.expert_option_acc_limiter,
    "limiter" to R.string.expert_option_limiter,
    "park_front_rear" to R.string.expert_option_park_front_rear,
    "park_rear" to R.string.expert_option_park_rear,
    "language_fr" to R.string.expert_language_fr,
    "language_en" to R.string.expert_language_en,
    "language_it" to R.string.expert_language_it,
    "language_de" to R.string.expert_language_de,
    "language_es" to R.string.expert_language_es,
    "language_nl" to R.string.expert_language_nl,
    "language_pt" to R.string.expert_language_pt,
    "language_tr" to R.string.expert_language_tr,
    "language_pl" to R.string.expert_language_pl,
    "language_sv" to R.string.expert_language_sv,
    "language_fi" to R.string.expert_language_fi,
    "language_bg" to R.string.expert_language_bg,
    "language_sl" to R.string.expert_language_sl,
    "language_el" to R.string.expert_language_el,
    "language_ro" to R.string.expert_language_ro,
    "language_hu" to R.string.expert_language_hu,
    "language_sk" to R.string.expert_language_sk,
    "language_cs" to R.string.expert_language_cs,
    "language_da" to R.string.expert_language_da,
    "language_et" to R.string.expert_language_et,
    "language_lv" to R.string.expert_language_lv,
    "language_lt" to R.string.expert_language_lt,
    "language_hr" to R.string.expert_language_hr,
)

/** Every key of the functions has a text (checked by the tests). */
internal fun hasLabel(key: String): Boolean = key in LABELS
