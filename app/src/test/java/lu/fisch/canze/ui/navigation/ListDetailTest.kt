package lu.fisch.canze.ui.navigation

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import lu.fisch.canze.R
import lu.fisch.canze.domain.settings.UiStyle
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.SCREENSHOTS
import lu.fisch.canze.ui.TABLET
import lu.fisch.canze.ui.screenshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Plan 4 (AD.5): on a wide window a screen opened from Home is shown beside it, on a phone over it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class ListDetailTest {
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
        )
    }

    private fun upArrow() = compose.onNodeWithContentDescription(context.getString(R.string.navigate_up))

    @Test
    @Config(qualifiers = TABLET)
    fun tablet_showsTheScreenBesideHomeWithoutABackArrow() {
        show()
        compose.onNodeWithText(context.getString(R.string.nav_detail_placeholder)).assertIsDisplayed()

        compose.runOnIdle { navigator.open(Screen.ThemeTokens) }
        compose.onNodeWithText(HOME).assertIsDisplayed()
        compose.onNodeWithText(TOKEN).assertIsDisplayed()
        upArrow().assertDoesNotExist()
        compose.onNodeWithTag(topLevelTag(TopLevel.HOME)).assertIsSelected()

        // Home on the rail closes the screen
        compose.onNodeWithTag(topLevelTag(TopLevel.HOME)).performClick()
        compose.onNodeWithText(TOKEN).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.nav_detail_placeholder)).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = PHONE)
    fun phone_opensTheScreenOverHome() {
        show()
        compose.onNodeWithText(context.getString(R.string.nav_detail_placeholder)).assertDoesNotExist()

        compose.runOnIdle { navigator.open(Screen.ThemeTokens) }
        compose.onNodeWithText(TOKEN).assertIsDisplayed()
        compose.onNodeWithText(HOME).assertDoesNotExist()
        upArrow().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tabletScreenshot() {
        compose.screenshot("ListDetail_tablet") {
            CanzeNavigation(
                start = Screen.Home,
                canNavigate = { true },
                onExit = {},
                onBluetoothClick = {},
                navigator = navigator,
                home = { Text(HOME, Modifier.fillMaxSize()) },
                uiStyle = UiStyle.MODERN,
            )
        }
        compose.runOnIdle { navigator.open(Screen.ThemeTokens) }
        compose.onRoot().captureRoboImage("$SCREENSHOTS/ListDetail_tablet_open.png")
    }

    private companion object {
        const val HOME = "Home tiles"
        const val TOKEN = "Secondary text"
    }
}
