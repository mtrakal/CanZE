package lu.fisch.canze.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Margins and gaps of today's layouts. */
@Immutable
data class CanzeSpacing(
    /** `layout_margin="2dp"` around widgets. */
    val tiny: Dp = 2.dp,
    /** `layout_margin*="4dp"` around menu buttons. */
    val small: Dp = 4.dp,
    /** Info bars: `paddingBottom="5dp"`. */
    val infoBarBottom: Dp = 5.dp,
    /** `@dimen/activity_horizontal_margin` / `activity_vertical_margin`: screen padding. */
    val screen: Dp = 8.dp,
    /** Gap between two widgets (`layout_marginStart` / `marginBottom="8dp"`). */
    val widget: Dp = 8.dp,
    /** `layout_marginTop="10dp"`. */
    val medium: Dp = 10.dp,
    /** Preference rows: 16dp start padding (`androidx.preference`). */
    val setting: Dp = 16.dp,
    /** `layout_marginTop="6dp"` above a bold section label (ClimaTech "Temperatures"). */
    val sectionLabel: Dp = 6.dp,
)

/** Sizes of today's controls. */
@Immutable
data class CanzeDimens(
    /** AppCompat action bar on a phone: height, shadow, start of the title (after the back arrow). */
    val appBarHeight: Dp = 56.dp,
    val appBarElevation: Dp = 4.dp,
    val appBarTitleStart: Dp = 72.dp,
    /** The Bluetooth state icon in the app bar (`animated_menu_item`: 24dp wide, 16dp padding). */
    val appBarIconSize: Dp = 24.dp,
    val appBarIconPadding: Dp = 16.dp,
    /** The overflow ("⋮") button of an app bar with a menu. */
    val appBarOverflowWidth: Dp = 48.dp,
    /** `Widget.AppCompat.Button`: minimum height and width. */
    val buttonMinHeight: Dp = 48.dp,
    val buttonMinWidth: Dp = 88.dp,
    /** Inset of the button background inside its bounds (`abc_button_inset_*_material`). */
    val buttonInsetHorizontal: Dp = 4.dp,
    val buttonInsetVertical: Dp = 6.dp,
    /** Padding inside the button background (`abc_button_padding_*_material`). */
    val buttonPaddingHorizontal: Dp = 8.dp,
    val buttonPaddingVertical: Dp = 4.dp,
    val buttonElevation: Dp = 2.dp,
    /** Icon left of a menu button text (the drawables are 48dp). */
    val buttonIcon: Dp = 48.dp,
    /** Extra vertical room of a menu button label: two-line labels make the button higher than its icon. */
    val buttonTextPaddingVertical: Dp = 10.dp,
    /** Gap between that icon and the text. */
    val buttonIconGap: Dp = 8.dp,
    /** One line of a setting. */
    val settingMinHeight: Dp = 56.dp,
    /** Horizontal progress bars: `android:minHeight="25dp"`; the thin "aim" bars 9dp. */
    val progressBarHeight: Dp = 25.dp,
    val progressBarThinHeight: Dp = 9.dp,
    /** `progressBarStyleLarge`: the loading spinner of the main menu. */
    val spinnerLarge: Dp = 76.dp,
    /** `?android:listDivider` between the rows of a `ListView`. */
    val listDivider: Dp = 1.dp,
    /** Frame line of a widget. */
    val widgetBorder: Dp = 1.dp,
    /**
     * `@android:style/Widget.SeekBar` (Range): view height (the thumb drawable), track height
     * (`min/maxHeight` 20dp), start/end padding, corner radius of `progress_horizontal`.
     */
    val seekBarHeight: Dp = 29.dp,
    val seekBarTrackHeight: Dp = 20.dp,
    val seekBarPadding: Dp = 16.dp,
    val seekBarCorner: Dp = 5.dp,
    /** Its `seek_thumb` (visible part), the gap it cuts into the track (`splitTrack`), its corners and shadow. */
    val seekBarThumbWidth: Dp = 14.dp,
    val seekBarThumbHeight: Dp = 27.dp,
    val seekBarThumbGap: Dp = 32.dp,
    val seekBarThumbCorner: Dp = 3.dp,
    val seekBarThumbShadow: Dp = 4.dp,
    /** `layout_height="100dp"` of a small time plot (ClimaTech compressor). */
    val smallPlotHeight: Dp = 100.dp,
    /**
     * A `TableRow` of 14sp `TextView`s (value tables of ClimaTech, AuxBattTech): 51px at 420dpi in
     * the baselines, 2px more than a 14sp line in Compose (the text stays at the top).
     */
    val tableRowHeight: Dp = 19.4.dp,
)

/** Corner radii: AppCompat buttons have 2dp corners (`abc_control_corner_material`). */
internal val CanzeShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(2.dp),
    large = RoundedCornerShape(2.dp),
    extraLarge = RoundedCornerShape(2.dp),
)
