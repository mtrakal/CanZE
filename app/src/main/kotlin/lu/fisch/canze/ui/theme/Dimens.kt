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
    /** `layout_marginTop="20dp"` between table rows and the 20dp gap column (`layout_width="20dp"`, Charging). */
    val large: Dp = 20.dp,
    /** `android:padding="5dp"` of a text box (the help text of the firmware screen). */
    val textPadding: Dp = 5.dp,
    /** Empty `TextView`s with `layout_height="20dp"` between blocks (tires screen). */
    val block: Dp = 20.dp,
    /** `layout_marginTop="40dp"` (the info text of `activity_braking`). */
    val extraLarge: Dp = 40.dp,
    /** `layout_margin*="16dp"` (Speedcontrol debug line). */
    val edge: Dp = 16.dp,
    /** `layout_margin*="32dp"` (Speedcontrol log and details). */
    val wide: Dp = 32.dp,
    /** `layout_marginTop="28dp"` (Speedcontrol title). */
    val titleTop: Dp = 28.dp,
    /** `layout_marginTop="16dp"` above a heading (Logging "Selected fields"). */
    val section: Dp = 16.dp,
    /** `activity_can_see.xml`: indented controls (`layout_marginStart="32dp"`, also the 32dp gap above "Password"). */
    val indent: Dp = 32.dp,
    /** `activity_can_see.xml`: the gaps between a label and its field, 64dp (SSID) and 20dp (Password). */
    val fieldGapWide: Dp = 64.dp,
    val fieldGap: Dp = 20.dp,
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
    /** `androidx.preference` rows: 16dp above and below the title and summary. */
    val settingPaddingVertical: Dp = 16.dp,
    /** Category title: 24dp above, 8dp below (measured in `SettingsActivity.png`); a 1dp divider above all but the first. */
    val settingCategoryTop: Dp = 24.dp,
    val settingCategoryBottom: Dp = 8.dp,
    /**
     * Platform `Switch` of a `SwitchPreference` (measured): 47dp wide, a 20dp thumb 3.5dp from the
     * ends with a 1dp shadow, a 23dp × 14dp track centred under the thumb's path.
     */
    val switchWidth: Dp = 47.dp,
    val switchThumb: Dp = 20.dp,
    val switchThumbInset: Dp = 3.5.dp,
    val switchThumbElevation: Dp = 1.dp,
    val switchTrackWidth: Dp = 23.dp,
    val switchTrackHeight: Dp = 14.dp,
    /** Horizontal progress bars: `android:minHeight="25dp"`; the thin "aim" bars 9dp. */
    val progressBarHeight: Dp = 25.dp,
    val progressBarThinHeight: Dp = 9.dp,
    /** `progressBarStyleLarge`: the loading spinner of the main menu. */
    val spinnerLarge: Dp = 76.dp,
    /** `?android:listDivider` between the rows of a `ListView`. */
    val listDivider: Dp = 1.dp,
    /** Frame line of a widget. */
    val widgetBorder: Dp = 1.dp,
    /** App bar overflow button: `abc_action_button_min_width_overflow_material` 36dp, 4dp from the end. */
    val overflowButtonWidth: Dp = 36.dp,
    val overflowButtonEnd: Dp = 4.dp,
    /** The average speed value: `layout_height="178dp"` (`activity_speedcontrol`). */
    val speedValueHeight: Dp = 178.dp,
    /** The line of a plain platform progress bar (`progress_bar_height_material`), centred in the bar. */
    val progressLineHeight: Dp = 4.dp,
    /** `Spinner` with `simple_list_item_1` items: 16dp item padding (`listPreferredItemPaddingStart/End`). */
    val spinnerItemPadding: Dp = 16.dp,
    /** Spinner item height (`listPreferredItemHeightSmall`), also the rows of its dropdown. */
    val spinnerItemMinHeight: Dp = 48.dp,
    /** Space for the dropdown triangle at the end of a spinner (padding of the spinner background). */
    val spinnerCaretSpace: Dp = 48.dp,
    /** The dropdown triangle: 10dp × 5dp, centred in [spinnerCaretSpace]. */
    val spinnerCaretWidth: Dp = 10.dp,
    val spinnerCaretHeight: Dp = 5.dp,
    /** Start of the app bar title without a back arrow (`contentInsetStart`, 16dp). */
    val appBarContentInset: Dp = 16.dp,
    /** AppCompat `RadioButton` / `CheckBox` button drawable (`abc_btn_radio_material`, `abc_btn_check_material`): 32dp. */
    val compoundButton: Dp = 32.dp,
    /** `abc_edit_text_material` insets: 4dp at the sides, 10dp top, 7dp bottom; the 1dp underline, text 4dp above it. */
    val editTextInsetHorizontal: Dp = 4.dp,
    val editTextInsetTop: Dp = 10.dp,
    val editTextInsetBottom: Dp = 7.dp,
    val editTextUnderline: Dp = 1.dp,
    val editTextPaddingBottom: Dp = 4.dp,
    /** `EditText` with `android:ems="10"` and wrap_content width: 10 × the 18sp line height plus the insets. */
    val editTextTenEms: Dp = 219.dp,
    /** `activity_can_see.xml`: the radio group (201dp × 103dp) and the SSID field (215dp). */
    val canSeeRadioGroupWidth: Dp = 201.dp,
    val canSeeRadioGroupHeight: Dp = 103.dp,
    val canSeeSsidWidth: Dp = 215.dp,
    /** `logger_field.xml`: one logged field, 40dp high. */
    val loggerRowHeight: Dp = 40.dp,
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
