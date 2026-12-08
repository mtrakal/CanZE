package lu.fisch.canze.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.DynamicPreviewSchemes
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The tokens at a glance (colours and text sizes), to check them against `docs/screenshots/xml`. */
@Composable
internal fun TokenSheet() {
    val c = CanzeTheme.colors
    Column(
        Modifier.background(c.background).padding(CanzeTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(CanzeTheme.spacing.small),
    ) {
        Text("App bar", Modifier.background(c.appBar).padding(CanzeTheme.spacing.screen), color = c.onAppBar, style = CanzeTheme.text.appBarTitle)
        Text("BUTTON", Modifier.background(c.button).padding(CanzeTheme.spacing.screen), color = c.onButton, style = CanzeTheme.text.button)
        Text("Widget", Modifier.background(c.widgetBackground).padding(CanzeTheme.spacing.screen), color = c.widgetForeground)
        Text("Accent / link", color = c.accent)
        Text("Secondary text", color = c.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(CanzeTheme.spacing.tiny)) {
            val chart = c.chart
            listOf(chart.red, chart.blue, chart.lime, chart.barGreen, chart.navy, chart.dodgerBlue, chart.darkViolet, chart.second)
                .forEach { Swatch(it) }
        }
        listOf(
            CanzeTheme.text.tiny,
            CanzeTheme.text.small,
            CanzeTheme.text.body,
            CanzeTheme.text.medium,
            CanzeTheme.text.large,
            CanzeTheme.text.value,
            CanzeTheme.text.valueHuge,
        ).forEach { Text("${it.fontSize}", color = c.onBackground, style = it) }
    }
}

@Composable
private fun Swatch(color: Color) = Box(Modifier.size(24.dp).background(color))

@PreviewAll
@Composable
private fun TokensPreview() = CanzePreview { TokenSheet() }

/** Material You with a fixed stand-in for the wallpaper colours. */
@PreviewAll
@Composable
private fun TokensDynamicPreview() {
    val dark = isSystemInDarkTheme()
    CanzeTheme(darkTheme = dark, dynamicScheme = DynamicPreviewSchemes.of(dark)) { TokenSheet() }
}
