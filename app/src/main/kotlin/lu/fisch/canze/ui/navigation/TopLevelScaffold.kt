package lu.fisch.canze.ui.navigation

import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.window.core.layout.WindowSizeClass
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The test tag of the bar item of [item]. */
fun topLevelTag(item: TopLevel): String = "top_level_${item.name}"

/**
 * The navigation of the modern style around [content] (plan 4, AD.2): a bar at the bottom on a narrow
 * window, a rail at the side on a wider one (landscape, unfolded, tablet). Hidden while [selected] is
 * null, so a nested screen gets the whole window.
 */
@Composable
fun TopLevelScaffold(selected: TopLevel?, onSelect: (TopLevel) -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val wide = currentWindowAdaptiveInfoV2().windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val type = when {
        selected == null -> NavigationSuiteType.None
        wide -> NavigationSuiteType.NavigationRail
        else -> NavigationSuiteType.NavigationBar
    }
    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TopLevel.entries.forEach { item ->
                item(
                    selected = item == selected,
                    onClick = { onSelect(item) },
                    icon = { Icon(painterResource(item.icon), contentDescription = null) },
                    label = { Text(stringResource(item.title)) },
                    modifier = Modifier.testTag(topLevelTag(item)),
                )
            }
        },
        modifier = modifier,
        layoutType = type,
        content = content,
    )
}

@PreviewAll
@Composable
private fun TopLevelScaffoldPreview() {
    CanzePreview(showWholeScreen = true) {
        ModernTheme {
            TopLevelScaffold(selected = TopLevel.BATTERY, onSelect = {}) {}
        }
    }
}
