package lu.fisch.canze.ui.expert

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.domain.expert.ExpertFunctions
import lu.fisch.canze.domain.expert.ExpertOption

/* The texts of the expert mode: every key of [ExpertFunctions] (function, field, option, preset) has one. */

@Composable
internal fun optionText(option: ExpertOption): String = stringResource(label(option.key))

internal fun hexId(id: Int): String = Integer.toHexString(id).uppercase(Locale.ROOT)

/** The text of a function, field, option or preset key; the key itself is shown by no one. */
@StringRes
internal fun label(key: String): Int = LABELS[key] ?: R.string.expert_not_read

@StringRes
internal fun dangerText(key: String): Int = DANGER_TEXTS[key] ?: R.string.expert_warning

internal val FUNCTION_TEXTS = mapOf(
    ExpertFunctions.TCU_SERVICES.key to R.string.expert_fn_tcu_services_text,
    ExpertFunctions.R_LINK_PROJECTION.key to R.string.expert_fn_rlink_projection_text,
)

private val DANGER_TEXTS = mapOf(ExpertFunctions.CHARGE_INHIBITION to R.string.expert_danger_charge_inhibition)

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
)

/** Every key of the functions has a text (checked by the tests). */
internal fun hasLabel(key: String): Boolean = key in LABELS
