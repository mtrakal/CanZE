package lu.fisch.canze.ui.settings

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import lu.fisch.canze.R
import lu.fisch.canze.domain.settings.ThemeMode
import lu.fisch.canze.domain.settings.UiStyle

/** Theme and app style. */
@Composable
internal fun AppearanceGroup(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    val themes = ThemeMode.available(Build.VERSION.SDK_INT)
    SettingsGroup(
        {
            GroupRow(it, R.drawable.ic_palette, stringResource(R.string.settings_theme), below = {
                SegmentedChoice(themes.map { theme -> stringResource(theme.shortLabel()) }, themes.indexOf(state.theme), onSelect = { index ->
                    onIntent(SettingsIntent.Pick(ChoiceSetting.THEME, themes[index].key))
                })
            })
        },
        {
            GroupRow(
                it,
                R.drawable.ic_grid,
                stringResource(
                    R.string.settings_style,
                ),
                summary = stringResource(R.string.settings_style_text),
                below = {
                    StyleTiles(state.uiStyle == UiStyle.MODERN, onSelect = { modern ->
                        onIntent(SettingsIntent.Pick(ChoiceSetting.UI_STYLE, (if (modern) UiStyle.MODERN else UiStyle.CLASSIC).key))
                    })
                },
            )
        },
    )
}

/** Safe driving, the colour limits ([onLimits] opens their sheet) and the distance unit. */
@Composable
internal fun DrivingGroup(state: SettingsState, onIntent: (SettingsIntent) -> Unit, onLimits: () -> Unit) {
    val toggle = { setting: SwitchSetting -> { on: Boolean -> onIntent(SettingsIntent.Toggle(setting, on)) } }
    SettingsGroup(
        {
            GroupRow(
                it,
                R.drawable.ic_shield,
                stringResource(R.string.settings_safe_driving),
                summary = stringResource(R.string.settings_safe_driving_text),
                onClick = { onIntent(SettingsIntent.Toggle(SwitchSetting.SAFE_DRIVING_MODE, !state.safeDrivingMode)) },
                trailing = { SettingSwitch(state.safeDrivingMode, toggle(SwitchSetting.SAFE_DRIVING_MODE)) },
            )
        },
        {
            GroupRow(
                it,
                R.drawable.ic_speed,
                stringResource(R.string.settings_limits),
                summary = stringResource(R.string.settings_limits_text),
                onClick = { onLimits() },
                trailing = { Chevron() },
                below = { LimitsBar(state.ecoLimitKw, state.highLimitKw) },
            )
        },
        {
            GroupRow(it, R.drawable.ic_ruler, stringResource(R.string.settings_distance), below = {
                SegmentedChoice(
                    listOf(stringResource(R.string.settings_km), stringResource(R.string.settings_miles)),
                    if (state.miles) 1 else 0,
                    onSelect = { index -> onIntent(SettingsIntent.Toggle(SwitchSetting.MILES, index == 1)) },
                )
            })
        },
    )
}

/** The start screen ([onStartup] opens its sheet) and the custom buttons. */
@Composable
internal fun StartGroup(state: SettingsState, onIntent: (SettingsIntent) -> Unit, onStartup: () -> Unit) {
    val start = state.startupChoices.firstOrNull { it.value == state.startup }?.label.orEmpty()
    SettingsGroup(
        {
            GroupRow(
                it,
                R.drawable.ic_home,
                stringResource(R.string.settings_start_with),
                summary = start.ifEmpty { null },
                onClick = { onStartup() },
                trailing = { Chevron() },
            )
        },
        {
            GroupRow(
                it,
                R.drawable.ic_grid,
                stringResource(R.string.settings_custom_screen),
                summary = stringResource(R.string.settings_custom_screen_text),
                onClick = { onIntent(SettingsIntent.ConfigureCustomButtons) },
                trailing = { Chevron() },
            )
        },
    )
}

/** Background Bluetooth and the ISO-TP fields. */
@Composable
internal fun ConnectionGroup(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    val toggle = { setting: SwitchSetting -> { on: Boolean -> onIntent(SettingsIntent.Toggle(setting, on)) } }
    SettingsGroup(
        {
            SwitchRow(
                it,
                R.drawable.ic_bluetooth,
                R.string.settings_background,
                R.string.settings_background_text,
                state.backgroundMode,
                toggle(SwitchSetting.BACKGROUND_MODE),
            )
        },
        {
            SwitchRow(
                it,
                R.drawable.ic_plug,
                R.string.settings_isotp,
                R.string.settings_isotp_text,
                state.isotpFields,
                toggle(SwitchSetting.ISOTP_FIELDS),
            )
        },
    )
}

/** Messages, the logs and clearing the cache ([onClearCache] asks first). */
@Composable
internal fun TroubleshootingGroup(state: SettingsState, onIntent: (SettingsIntent) -> Unit, onClearCache: () -> Unit) {
    val toggle = { setting: SwitchSetting -> { on: Boolean -> onIntent(SettingsIntent.Toggle(setting, on)) } }
    val scheme = MaterialTheme.colorScheme
    SettingsGroup(
        {
            GroupRow(it, R.drawable.ic_info, stringResource(R.string.settings_messages), below = {
                SegmentedChoice(
                    listOf(R.string.settings_messages_basic, R.string.settings_messages_dongle, R.string.settings_messages_car).map { res ->
                        stringResource(res)
                    },
                    SettingsViewModel.TOAST_LEVELS.indexOf(state.toastLevel),
                    onSelect = { index ->
                        onIntent(SettingsIntent.Pick(ChoiceSetting.TOAST_LEVEL, SettingsViewModel.TOAST_LEVELS[index].value.toString()))
                    },
                )
            })
        },
        {
            SwitchRow(
                it,
                R.drawable.ic_bug,
                R.string.settings_debug_log,
                R.string.settings_debug_log_text,
                state.debugLog,
                toggle(SwitchSetting.DEBUG_LOG),
            )
        },
        {
            SwitchRow(
                it,
                R.drawable.ic_bug,
                R.string.settings_field_log,
                R.string.settings_field_log_text,
                state.fieldLog,
                toggle(SwitchSetting.FIELD_LOG),
            )
        },
        {
            GroupRow(it, R.drawable.ic_delete, stringResource(R.string.settings_clear_cache), onClick = {
                onClearCache()
            }, titleColor = scheme.error)
        },
    )
}

/** A row with a switch; the whole row switches it. */
@Composable
internal fun SwitchRow(
    shape: Shape,
    @DrawableRes icon: Int,
    @StringRes title: Int,
    @StringRes summary: Int,
    on: Boolean,
    onChange: (Boolean) -> Unit,
) {
    GroupRow(
        shape,
        icon,
        stringResource(title),
        summary = stringResource(summary),
        onClick = { onChange(!on) },
        trailing = { SettingSwitch(on, onChange) },
    )
}

@Composable
internal fun Chevron() {
    Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@StringRes
private fun ThemeMode.shortLabel(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.settings_theme_system
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
    ThemeMode.DYNAMIC -> R.string.settings_theme_dynamic
}
