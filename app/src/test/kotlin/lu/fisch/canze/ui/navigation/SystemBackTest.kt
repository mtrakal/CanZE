package lu.fisch.canze.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import lu.fisch.canze.domain.settings.UiStyle
import lu.fisch.canze.ui.PHONE
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The system back (gesture or button) on the main menu: from another page to the home page, on the home
 * page twice to leave (bug of 2026-11-23: the gesture left the app from the Driving page).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = PHONE)
class SystemBackTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val navigator = ScreenNavigator()
    private var exits = 0
    private var hints = 0

    private fun show(uiStyle: UiStyle = UiStyle.MODERN) = compose.setContent {
        CanzeNavigation(
            start = Screen.Home,
            canNavigate = { true },
            onExit = { exits++ },
            onBluetoothClick = {},
            onExitHint = { hints++ },
            navigator = navigator,
            home = { Text(HOME, Modifier.fillMaxSize()) },
            uiStyle = uiStyle,
            pageContent = { item -> Text(item.name, Modifier.fillMaxSize()) },
        )
    }

    private fun systemBack() {
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun backOnAPage_returnsToTheHomePage() {
        show()
        compose.runOnIdle { navigator.open(Screen.Driving) }
        compose.onNodeWithText(TopLevel.DRIVING.name).assertIsDisplayed()

        systemBack()

        compose.onNodeWithText(HOME).assertIsDisplayed()
        assertEquals(0, exits)
        assertEquals(0, hints)
    }

    @Test
    fun backOnTheHomePage_leavesOnlyWhenPressedTwice() {
        show()

        systemBack()
        assertEquals(1, hints)
        assertEquals(0, exits)
        compose.onNodeWithText(HOME).assertIsDisplayed()

        systemBack()
        assertEquals(1, exits)
    }

    @Test
    fun classicStyle_leavesTheMenuOnlyWhenPressedTwiceToo() {
        show(UiStyle.CLASSIC)

        systemBack()
        systemBack()

        assertEquals(1, hints)
        assertEquals(1, exits)
    }

    private companion object {
        const val HOME = "Home tiles"
    }
}
