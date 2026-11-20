package lu.fisch.canze.ui.navigation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.layout.PaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.SceneStrategy
import lu.fisch.canze.R
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/** The panes of the window: two side by side from the expanded width (840 dp), one below. */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun paneDirective(): PaneScaffoldDirective = calculatePaneScaffoldDirective(currentWindowAdaptiveInfo())

/** True where [directive] puts two panes side by side. */
fun twoPanes(directive: PaneScaffoldDirective): Boolean = directive.maxHorizontalPartitions > 1

/**
 * List and detail of the modern style on a wide window (plan 4, AD.5): the main menu on its Home page
 * is the list, a screen opened from it the detail beside it. Entries without pane metadata (and every
 * entry on a narrower window) keep the whole window.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun rememberListDetail(directive: PaneScaffoldDirective): SceneStrategy<NavKey> =
    rememberListDetailSceneStrategy(shouldHandleSinglePaneLayout = false, directive = directive)

/**
 * True where the main menu is the list of a list and detail: in the [modern] style with [twoPanes], the
 * menu at the root of [backStack] and its Home [page] shown (other pages keep the whole window).
 */
fun showsHomeList(modern: Boolean, twoPanes: Boolean, backStack: List<NavKey>, page: Int): Boolean =
    modern && twoPanes && backStack.firstOrNull() == Screen.Home && page == TopLevel.HOME.ordinal

/**
 * The pane of [key]: with [homeList] (two panes, the Home page of the main menu shown) the main menu is
 * the list with a placeholder until a screen is opened, every other screen the detail; none otherwise.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun paneMetadata(key: NavKey, homeList: Boolean): Map<String, Any> = when {
    !homeList -> emptyMap()
    key == Screen.Home -> ListDetailSceneStrategy.listPane(detailPlaceholder = { DetailPlaceholder() })
    else -> ListDetailSceneStrategy.detailPane()
}

/** The detail pane before a screen is opened: the logo and a hint. */
@Composable
private fun DetailPlaceholder(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxSize().background(scheme.surfaceContainerLow).padding(PADDING),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(R.mipmap.ic_launcher), contentDescription = null, modifier = Modifier.size(LOGO))
        Text(
            stringResource(R.string.nav_detail_placeholder),
            Modifier.padding(top = PADDING),
            style = ModernTheme.type.body,
            color = scheme.onSurfaceVariant,
        )
    }
}

private val LOGO = 72.dp
private val PADDING = 16.dp

@PreviewAll
@Composable
private fun DetailPlaceholderPreview() = CanzePreview(showWholeScreen = true) {
    ModernTheme { DetailPlaceholder() }
}
