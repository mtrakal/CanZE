package lu.fisch.canze.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Text as a View `TextView` draws it today: system font (Roboto), no extra letter spacing, the
 * font padding included, the line height of the font. Material 3 defaults differ on all of these.
 */
private fun viewText(size: TextUnit, weight: FontWeight = FontWeight.Normal, letterSpacing: TextUnit = 0.sp) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size,
    letterSpacing = letterSpacing,
    platformStyle = PlatformTextStyle(includeFontPadding = true),
)

/**
 * The fixed text sizes of today's layouts (`android:textSize`), one token per size. Screens use
 * these where the XML set a size; everything else uses `MaterialTheme.typography`.
 */
@Immutable
data class CanzeTextStyles(
    /** 10sp: table cells and small captions (ChargingTech, AllData, …). */
    val tiny: TextStyle = viewText(10.sp),
    /** 12sp. */
    val small: TextStyle = viewText(12.sp),
    /** 14sp: default `TextView`. */
    val body: TextStyle = viewText(14.sp),
    /** 18sp: info texts, values in lists. */
    val medium: TextStyle = viewText(18.sp),
    /** 20sp. */
    val large: TextStyle = viewText(20.sp),
    /** 22sp: `?android:textAppearanceLarge`. */
    val appearanceLarge: TextStyle = viewText(22.sp),
    /** 24sp: values. */
    val value: TextStyle = viewText(24.sp),
    /** 36sp. */
    val valueLarge: TextStyle = viewText(36.sp),
    /** 40sp. */
    val valueLarger: TextStyle = viewText(40.sp),
    /** 48sp: big values (Summary, Driving, Charging). */
    val valueHuge: TextStyle = viewText(48.sp),
    /** 96sp. */
    val display: TextStyle = viewText(96.sp),
    /** 100sp. */
    val displayLarge: TextStyle = viewText(100.sp),
    /** `Widget.AppCompat.Button`: 14sp medium, all caps (callers upper-case the text), no letter spacing. */
    val button: TextStyle = viewText(14.sp, FontWeight.Medium),
    /** App bar title: `TextAppearance.AppCompat.Widget.ActionBar.Title`, 20sp medium. */
    val appBarTitle: TextStyle = viewText(20.sp, FontWeight.Medium),
    /** Preference title 16sp and summary 14sp (`androidx.preference`). */
    val settingTitle: TextStyle = viewText(16.sp),
    val settingSummary: TextStyle = viewText(14.sp),
    /** Settings category title: 14sp medium in the accent colour. */
    val settingCategory: TextStyle = viewText(14.sp, FontWeight.Medium),
    /** 16sp: row labels of tables built in code (`SummaryActivity`: `setTextSize(16f)`). */
    val label: TextStyle = viewText(16.sp),
    /** 14sp bold: `TextView` with `textStyle="bold"` (section titles of `activity_prediction`). */
    val bodyBold: TextStyle = viewText(14.sp, FontWeight.Bold),
    /** 16sp: `?android:textAppearanceListItemSmall` (`simple_list_item_1`: spinner items and their dropdown). */
    val listItem: TextStyle = viewText(16.sp),
)

/** Material 3 type scale on the View text metrics, for Material components. */
internal fun CanzeTextStyles.toTypography() = Typography(
    displayLarge = displayLarge,
    displayMedium = valueHuge,
    displaySmall = valueLarge,
    headlineLarge = valueLarger,
    headlineMedium = value,
    headlineSmall = appearanceLarge,
    titleLarge = appBarTitle,
    titleMedium = settingTitle,
    titleSmall = settingCategory,
    bodyLarge = settingTitle,
    bodyMedium = body,
    bodySmall = small,
    labelLarge = button,
    labelMedium = small,
    labelSmall = tiny,
)
