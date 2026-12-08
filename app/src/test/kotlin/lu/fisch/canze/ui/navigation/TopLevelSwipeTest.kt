package lu.fisch.canze.ui.navigation

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import lu.fisch.canze.R
import lu.fisch.canze.domain.settings.UiStyle
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.TABLET
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The modern menu in the real navigation host: swipes end on a whole page in step with the bar, a screen
 * opened from any page covers the whole window (the tablet bugs of 2026-11-23).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class TopLevelSwipeTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()
    private val navigator = ScreenNavigator()

    private fun show() = compose.setContent {
        CanzeNavigation(
            start = Screen.Home,
            canNavigate = { true },
            onExit = {},
            onBluetoothClick = {},
            navigator = navigator,
            home = { Text(HOME, Modifier.fillMaxSize()) },
            uiStyle = UiStyle.MODERN,
            pageContent = { item -> Text(item.name, Modifier.fillMaxSize()) },
        )
    }

    private fun swipe(from: String, left: Boolean) {
        compose.onNodeWithText(from).performTouchInput { if (left) swipeLeft() else swipeRight() }
        compose.waitForIdle()
    }

    private fun assertPage(item: TopLevel, text: String = item.name) {
        compose.onNodeWithTag(topLevelTag(item)).assertIsSelected()
        compose.onNodeWithText(text).assertIsDisplayed().assertLeftPositionInRootIsEqualTo(RAIL)
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tablet_swipesEndOnWholePages() {
        show()
        assertPage(TopLevel.HOME, HOME)

        swipe(HOME, left = true)
        assertPage(TopLevel.DRIVING)
        swipe(TopLevel.DRIVING.name, left = true)
        assertPage(TopLevel.BATTERY)
        swipe(TopLevel.BATTERY.name, left = false)
        assertPage(TopLevel.DRIVING)
        swipe(TopLevel.DRIVING.name, left = false)
        assertPage(TopLevel.HOME, HOME)
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tablet_aScreenFromAPageCoversTheWindowAndBackReturnsToIt() {
        show()
        compose.onNodeWithTag(topLevelTag(TopLevel.BATTERY)).performClick()
        assertPage(TopLevel.BATTERY)

        compose.runOnIdle { navigator.open(Screen.ThemeTokens) }
        compose.onNodeWithText(TOKEN).assertIsDisplayed()
        compose.onNodeWithText(TopLevel.BATTERY.name).assertDoesNotExist()

        compose.onNodeWithContentDescription(context.getString(R.string.navigate_up)).performClick()
        assertPage(TopLevel.BATTERY)
        swipe(TopLevel.BATTERY.name, left = true)
        assertPage(TopLevel.CHARGING)
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tablet_aScreenFromHomeCoversTheWindowToo() {
        show()
        compose.runOnIdle { navigator.open(Screen.ThemeTokens) }
        compose.onNodeWithText(TOKEN).assertIsDisplayed()
        compose.onNodeWithText(HOME).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = PHONE)
    fun phone_swipesEndOnWholePages() {
        show()
        swipe(HOME, left = true)
        compose.onNodeWithTag(topLevelTag(TopLevel.DRIVING)).assertIsSelected()
        compose.onNodeWithText(TopLevel.DRIVING.name).assertIsDisplayed().assertLeftPositionInRootIsEqualTo(0.dp)
    }

    private companion object {
        const val HOME = "Home tiles"
        const val TOKEN = "Secondary text"

        // the width of the navigation rail
        val RAIL = 80.dp
    }
}
