package lu.fisch.canze.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * All colours of the app. Screens use only these (via [CanzeTheme.colors]) or
 * `MaterialTheme.colorScheme`, never `Color(0x…)`: a redesign then only swaps the two palettes
 * below.
 *
 * The values are today's look (`Theme.AppCompat.DayNight` with its default colours, the former
 * colour resources and the widget colours of `lu.fisch.awt.Color`), measured in
 * `docs/screenshots/xml`.
 */
@Immutable
data class CanzeColors(
    /** Window background (`?android:colorBackground`). */
    val background: Color,
    /** Primary text (`?android:textColorPrimary`). */
    val onBackground: Color,
    /** Secondary text, summaries, hints (`?android:textColorSecondary`). */
    val textSecondary: Color,
    /** App bar (`?colorPrimary`). */
    val appBar: Color,
    val onAppBar: Color,
    /** Accent: links, switches, category titles (`?colorAccent`). */
    val accent: Color,
    /** Menu buttons and the info bars below/among the widgets (`?colorButtonNormal`). */
    val button: Color,
    val onButton: Color,
    /** Dialogs and popup menus (`?colorBackgroundFloating`). */
    val floating: Color,
    /** Divider lines in lists and settings. */
    val divider: Color,
    /** Background of a drawn widget (graph, tacho, label). */
    val widgetBackground: Color,
    /** Lines, ticks and texts of a widget (`?android:colorForeground`). */
    val widgetForeground: Color,
    /** Widget frame and grid. */
    val widgetGrid: Color,
    /** Chart series and value ranges; the same in both themes (as today). */
    val chart: ChartColors,
    /** The tapped ECU line of the firmware screen (`setBackgroundColor(-0x7f7f80)`: #808080 in both themes). */
    val selection: Color = Color(0xFF808080),
    /**
     * A tire state in alarm (`TiresActivity.alarmColor`): `?colorButtonNormal` - 0x2020 in the light
     * theme, + 0x200000 in the dark one.
     */
    val alarm: Color = Color(0xFFD6B7B7),
    /**
     * Text of a disabled button or edit field: `?android:colorForeground` at `?android:disabledAlpha`
     * (0.26 light, 0.30 dark), as `abc_primary_text_material_*` draws it.
     */
    val textDisabled: Color = Color(0x42000000),
    /**
     * Plain platform progress bar (`?android:attr/progressBarStyleHorizontal` without a CanZE
     * drawable): the progress line in the device default accent (#008577 measured in
     * `FieldTestActivity.png`; no dark baseline, the dark value is the dark accent).
     */
    val progress: Color,
    /** Its track: `?android:colorControlNormal` at `disabledAlpha` 0.3 (#D3D3D3 on the light background). */
    val progressTrack: Color,
    /** The dropdown triangle of a `Spinner` (`?colorControlNormal` on the caret), #646464 / #C1C1C1 measured. */
    val spinnerCaret: Color,
    /**
     * The settings (`androidx.preference` on the platform theme): category titles and the "on"
     * switch thumb in the device default accent (#008577 measured in `SettingsActivity.png`, the
     * dark value is the dark accent), not the app's [accent].
     */
    val settingAccent: Color,
    /** Switch track on: [settingAccent] at 26 % (#B9DBD8 measured on the light background). */
    val switchTrackOn: Color,
    /** Switch off: thumb #ECECEC measured (dark: `material_grey_400`), track black / white at 26 % / 30 %. */
    val switchThumbOff: Color,
    val switchTrackOff: Color,
)

/** Fixed colours of graphs, bars and value ranges (formerly colour resources and `lu.fisch.awt.Color`). */
@Immutable
data class ChartColors(
    val red: Color = Color(0xFFFF0000),
    val blue: Color = Color(0xFF0000FF),
    val green: Color = Color(0xFF00FF00),
    val greenDark: Color = Color(0xFF008000),
    val yellow: Color = Color(0xFFFFFF80),
    val gray: Color = Color(0xFF8A8A8A),
    val grayLight: Color = Color(0xFFCCCCCC),
    val grayDark: Color = Color(0xFF505050),
    /** Navy: aim bar. */
    val navy: Color = Color(0xFF000080),
    /** Lime / green: green bar. */
    val lime: Color = Color(0xFF00FF00),
    val barGreen: Color = Color(0xFF009900),
    /** Red / dark red: red bar. */
    val barRed: Color = Color(0xFFFF0000),
    val darkRed: Color = Color(0xFF8B0000),
    /** Dodger blue / dark violet: acceleration bar. */
    val dodgerBlue: Color = Color(0xFF1E90FF),
    val darkViolet: Color = Color(0xFF9400D3),
    /** Transparent green / red: delta bar graph (see `WidgetColor`, colour ranges). */
    val deltaGreen: Color = Color(0xFF30FF30),
    val deltaRed: Color = Color(0xFFFF3030),
    /** Second series. */
    val second: Color = Color(0xFFE0A000),
    /** Grey. */
    val grey: Color = Color(0xFF808080),
    val renaultRed: Color = Color(0xFFFA2404),
    val renaultBlue: Color = Color(0xFF0BC6D1),
    val renaultGreen: Color = Color(0xFF85C41A),
    val renaultYellow: Color = Color(0xFFFBCF00),
    /** `progressbar_canze*` gradients: #009900 → #000099 → #990099, deceleration #009999. */
    val barBlue: Color = Color(0xFF000099),
    val barPurple: Color = Color(0xFF990099),
    val barTeal: Color = Color(0xFF009999),
    /** `circular_progress_bar`: the ring of the loading spinners. */
    val spinner: Color = Color(0xFF007DD6),
    /** `@android:style/Widget.SeekBar` (`progress_horizontal`): progress gradient top / centre (75 %) / bottom. */
    val seekProgressTop: Color = Color(0xFFFFD300),
    val seekProgressCenter: Color = Color(0xFFFFB600),
    val seekProgressBottom: Color = Color(0xFFFFCB00),
    /** Its track gradient top / centre / bottom. */
    val seekTrackTop: Color = Color(0xFF9D9E9D),
    val seekTrackCenter: Color = Color(0xFF5A5D5A),
    val seekTrackBottom: Color = Color(0xFF747674),
    /** Its `seek_thumb`: light top, dark middle, light bottom edge, outline, shadow. */
    val seekThumbLight: Color = Color(0xFFF0F0F0),
    val seekThumbDark: Color = Color(0xFF818181),
    val seekThumbEdge: Color = Color(0xFFD0D0D0),
    val seekThumbOutline: Color = Color(0xFF6B6B6B),
    val seekThumbShadow: Color = Color(0x40000000),
)

val LightCanzeColors = CanzeColors(
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xDE000000),
    textSecondary = Color(0x8A000000),
    appBar = Color(0xFFF5F5F5),
    onAppBar = Color(0xDE000000),
    accent = Color(0xFF009688),
    button = Color(0xFFD6D7D7),
    onButton = Color(0xDE000000),
    floating = Color(0xFFFFFFFF),
    divider = Color(0x1F000000),
    widgetBackground = Color(0xFFF7FBF7),
    widgetForeground = Color(0xFF000000),
    widgetGrid = Color(0xFFBDC3BD),
    chart = ChartColors(),
    progress = Color(0xFF008577),
    progressTrack = Color(0x29000000),
    spinnerCaret = Color(0x99000000),
    settingAccent = Color(0xFF008577),
    switchTrackOn = Color(0x42008577),
    switchThumbOff = Color(0xFFECECEC),
    switchTrackOff = Color(0x42000000),
)

val DarkCanzeColors = CanzeColors(
    background = Color(0xFF303030),
    onBackground = Color(0xFFFFFFFF),
    textSecondary = Color(0xB3FFFFFF),
    appBar = Color(0xFF212121),
    onAppBar = Color(0xFFFFFFFF),
    accent = Color(0xFF80CBC4),
    button = Color(0xFF5A595B),
    onButton = Color(0xFFFFFFFF),
    floating = Color(0xFF424242),
    divider = Color(0x1FFFFFFF),
    widgetBackground = Color(0xFF313031),
    widgetForeground = Color(0xFFFFFFFF),
    widgetGrid = Color(0xFF8A8A8A),
    chart = ChartColors(),
    alarm = Color(0xFF7A595B),
    textDisabled = Color(0x4DFFFFFF),
    progress = Color(0xFF80CBC4),
    progressTrack = Color(0x36FFFFFF),
    spinnerCaret = Color(0xB3FFFFFF),
    settingAccent = Color(0xFF80CBC4),
    switchTrackOn = Color(0x4D80CBC4),
    switchThumbOff = Color(0xFFBDBDBD),
    switchTrackOff = Color(0x4DFFFFFF),
)

/** The Material 3 roles taken from the CanZE palette, for Material components (switches, dialogs). */
internal fun CanzeColors.toColorScheme(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = background,
        secondary = accent,
        onSecondary = background,
        background = background,
        onBackground = onBackground,
        surface = background,
        onSurface = onBackground,
        surfaceVariant = button,
        onSurfaceVariant = textSecondary,
        surfaceContainer = floating,
        surfaceContainerHigh = floating,
        surfaceContainerHighest = floating,
        outline = divider,
        outlineVariant = divider,
    )
}

/**
 * The tokens of the Material You theme: the UI chrome (backgrounds, text, app bar, buttons, dialogs,
 * dividers, accents, widget surfaces) takes the roles of the dynamic [scheme]. Fixed on purpose and
 * the same as in [LightCanzeColors] / [DarkCanzeColors]: [CanzeColors.chart] (gauge, delta and
 * series colours carry meaning), the tire [CanzeColors.alarm] and the firmware [CanzeColors.selection].
 */
internal fun dynamicCanzeColors(scheme: ColorScheme, dark: Boolean): CanzeColors {
    val base = if (dark) DarkCanzeColors else LightCanzeColors
    return base.copy(
        background = scheme.background,
        onBackground = scheme.onBackground,
        textSecondary = scheme.onSurfaceVariant,
        appBar = scheme.surfaceContainer,
        onAppBar = scheme.onSurface,
        accent = scheme.primary,
        button = scheme.secondaryContainer,
        onButton = scheme.onSecondaryContainer,
        floating = scheme.surfaceContainerHigh,
        divider = scheme.outlineVariant,
        widgetBackground = scheme.surfaceContainerLow,
        widgetForeground = scheme.onSurface,
        widgetGrid = scheme.outline,
        textDisabled = scheme.onSurface.copy(alpha = DISABLED_ALPHA),
        progress = scheme.primary,
        progressTrack = scheme.onSurface.copy(alpha = TRACK_ALPHA),
        spinnerCaret = scheme.onSurfaceVariant,
        settingAccent = scheme.primary,
        switchTrackOn = scheme.primary.copy(alpha = SWITCH_TRACK_ALPHA),
        switchThumbOff = scheme.outline,
        switchTrackOff = scheme.onSurface.copy(alpha = SWITCH_TRACK_ALPHA),
    )
}

private const val DISABLED_ALPHA = 0.38f
private const val TRACK_ALPHA = 0.12f
private const val SWITCH_TRACK_ALPHA = 0.26f

/**
 * The fixed colours of the drawn widgets (formerly `lu.fisch.awt.Color` and colour resources, besides black and white):
 * [ChartColors] are the same in both themes, so they are also used outside a composition (the
 * widgets of the old XML screens).
 */
val WidgetPalette = ChartColors()
