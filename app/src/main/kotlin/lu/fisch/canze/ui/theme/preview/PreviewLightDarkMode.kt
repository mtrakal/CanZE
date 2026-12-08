package lu.fisch.canze.ui.theme.preview

import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview

@Preview(
    name = "Light Mode",
    group = PreviewGroup.LIGHT_DARK_MODE,
    uiMode = Configuration.UI_MODE_NIGHT_NO,
)
@Preview(
    name = "Dark Mode",
    group = PreviewGroup.LIGHT_DARK_MODE,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
annotation class PreviewLightDarkMode
