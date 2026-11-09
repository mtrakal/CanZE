package lu.fisch.canze.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.news.News
import lu.fisch.canze.ui.components.CanzeButton
import lu.fisch.canze.ui.components.ViewText
import lu.fisch.canze.ui.theme.CanzeTheme
import lu.fisch.canze.ui.theme.preview.CanzePreview
import lu.fisch.canze.ui.theme.preview.PreviewAll

/**
 * The main menu (was the `ViewPager` of the old main activity with four fragments): swipe between the
 * [pages]; [busyPage] shows the loading spinner on that tab (while Settings open).
 */
@Composable
fun HomeScreen(
    pages: List<HomePage>,
    pagerState: PagerState,
    news: News?,
    busyPage: Int?,
    onOpen: (HomeButton) -> Unit,
    onLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    HorizontalPager(pagerState, modifier.fillMaxSize().background(CanzeTheme.colors.background), beyondViewportPageCount = 1) { index ->
        HomePageContent(pages[index], if (pages[index].showNews) news else null, busy = busyPage == index, onOpen, onLink)
    }
}

/** One tab: the button grid (scrolling), the news line, the spinner, the hint bar. */
@Composable
fun HomePageContent(
    page: HomePage,
    news: News?,
    busy: Boolean,
    onOpen: (HomeButton) -> Unit,
    onLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = CanzeTheme.spacing
    Column(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                for (row in page.buttons.chunked(2)) {
                    // a TableRow: both buttons as high as the higher one
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        for (button in row) {
                            MenuButton(button, onOpen, Modifier.weight(1f).fillMaxHeight().padding(spacing.small))
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                if (news != null) NewsLine(news, onLink)
            }
            if (busy) {
                CircularProgressIndicator(
                    Modifier.align(Alignment.Center).size(CanzeTheme.dimens.spinnerLarge),
                    color = CanzeTheme.colors.accent,
                )
            }
        }
        page.hint?.let { HintBar(stringResource(it)) }
    }
}

@Composable
private fun MenuButton(button: HomeButton, onOpen: (HomeButton) -> Unit, modifier: Modifier = Modifier) {
    val text = when (val label = button.label) {
        is Label.Res -> stringResource(label.id)
        is Label.Text -> label.text
    }
    CanzeButton(
        text,
        onClick = { onOpen(button) },
        // an invisible button still takes its place (View.INVISIBLE)
        modifier = if (button.visible) modifier else modifier.alpha(0f),
        enabled = button.visible,
        icon = painterResource(button.icon),
    )
}

/** `textNews`: grey, full width, 10dp side and 5dp bottom padding; HTML news with links. */
@Composable
private fun NewsLine(news: News, onLink: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = CanzeTheme.colors
    val spacing = CanzeTheme.spacing
    val lineModifier = modifier.fillMaxWidth().background(colors.button)
        .padding(start = spacing.medium, end = spacing.medium, bottom = spacing.infoBarBottom)
    if (news.isHtml) {
        val linkStyle = TextLinkStyles(SpanStyle(color = colors.accent, textDecoration = TextDecoration.Underline))
        val text = remember(news, linkStyle) {
            AnnotatedString.fromHtml(news.text, linkStyle) { link -> (link as? LinkAnnotation.Url)?.let { onLink(it.url) } }
        }
        Text(text, lineModifier, color = colors.textSecondary, style = CanzeTheme.text.body)
    } else {
        ViewText(news.text, lineModifier)
    }
}

/** The grey bar at the bottom of a tab: one centred text, 10dp side padding. */
@Composable
private fun HintBar(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().background(CanzeTheme.colors.button), contentAlignment = Alignment.Center) {
        ViewText(text, Modifier.padding(horizontal = CanzeTheme.spacing.medium))
    }
}

@PreviewAll
@Composable
private fun HomeMainPagePreview() = CanzePreview(showWholeScreen = true) {
    HomePageContent(HomeMenu.main(), News("Now ZE50 enabled!", isHtml = false), busy = false, onOpen = {}, onLink = {})
}

@PreviewAll
@Composable
private fun HomeTechnicalPagePreview() = CanzePreview(showWholeScreen = true) {
    HomePageContent(HomeMenu.technical(Car.ZOE_R90), news = null, busy = true, onOpen = {}, onLink = {})
}
