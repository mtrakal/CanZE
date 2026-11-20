package lu.fisch.canze.ui.navigation

import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The main menu of the modern style as pages of the [TopLevel] screens (plan 4, AD.3): the bar, a swipe,
 * back and opening a top-level screen turn the page; screens opened from a page go on [backStack] above it.
 */
@Stable
class TopLevelPages(val pager: PagerState, private val scope: CoroutineScope, private val backStack: MutableList<NavKey>) {
    /** The item the bar shows as selected, null while a screen covers the menu (not one [besideList]). */
    fun selected(besideList: Boolean = false): TopLevel? = TopLevel.selected(backStack, pager.currentPage, besideList)

    /** Shows [item]: closes the screens above the menu and turns to its page. */
    fun show(item: TopLevel) {
        while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        if (pager.currentPage != item.ordinal || pager.isScrollInProgress) scope.launch { pager.scrollToPage(item.ordinal) }
    }

    /** Back on the menu: from another page to the home page; false on the home page (back leaves the app). */
    fun back(): Boolean = (pager.currentPage != TopLevel.HOME.ordinal).also { if (it) show(TopLevel.HOME) }
}

@Composable
fun rememberTopLevelPages(backStack: NavBackStack<NavKey>): TopLevelPages {
    val pager = rememberPagerState { TopLevel.entries.size }
    val scope = rememberCoroutineScope()
    return remember(pager, scope, backStack) { TopLevelPages(pager, scope, backStack) }
}

/** The pages side by side; [swipe] false keeps the page (the driving HUD in landscape). */
@Composable
fun TopLevelPager(pages: TopLevelPages, swipe: Boolean, modifier: Modifier = Modifier, page: @Composable (TopLevel) -> Unit) {
    HorizontalPager(pages.pager, modifier, userScrollEnabled = swipe, key = { TopLevel.entries[it].name }) { index ->
        page(TopLevel.entries[index])
    }
}
