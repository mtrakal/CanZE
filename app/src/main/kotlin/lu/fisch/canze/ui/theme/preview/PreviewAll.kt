package lu.fisch.canze.ui.theme.preview

@Suppress("ktlint:standard:kdoc", "ktlint:standard:no-consecutive-comments")
/**
 * Merge all available previews into a single annotation.
 */
// @Preview
// @PreviewDevice
// @PreviewFontScale
@PreviewLightDarkMode
// @PreviewLocale
public annotation class PreviewAll

object PreviewGroup {
    const val DEVICE = "Devices"
    const val FONT_SCALE = "Font scale"
    const val LIGHT_DARK_MODE = "Light / dark mode"
    const val LOCALE = "Locale"
}
