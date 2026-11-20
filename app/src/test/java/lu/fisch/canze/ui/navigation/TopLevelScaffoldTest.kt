package lu.fisch.canze.ui.navigation

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.TABLET
import lu.fisch.canze.ui.home.HomeStatusState
import lu.fisch.canze.ui.home.ModernHomeScreen
import lu.fisch.canze.ui.home.homeGroups
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.modern.ModernTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The bar (rail) of the modern style: taps, hidden on nested screens, and how it looks on a phone and a tablet. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class TopLevelScaffoldTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun tapSelectsAnItemAndANestedScreenHidesTheBar() {
        var selected: TopLevel? by mutableStateOf(TopLevel.HOME)
        val taps = mutableListOf<TopLevel>()
        compose.setContent {
            ModernTheme {
                TopLevelScaffold(selected, onSelect = {
                    taps += it
                    selected = it
                }) {}
            }
        }

        compose.onNodeWithTag(topLevelTag(TopLevel.CHARGING)).performClick()
        compose.onNodeWithTag(topLevelTag(TopLevel.CHARGING)).assertIsSelected()
        assertEquals(listOf(TopLevel.CHARGING), taps)

        selected = null
        compose.onNodeWithTag(topLevelTag(TopLevel.CHARGING)).assertDoesNotExist()

        selected = TopLevel.CHARGING
        compose.onNodeWithTag(topLevelTag(TopLevel.CHARGING)).assertExists()
    }

    @Test
    fun swipeAndTapTurnThePagesAndAScreenAboveHidesTheBar() {
        val stack = NavBackStack<NavKey>(Screen.Home)
        compose.setContent {
            ModernTheme {
                val pages = rememberTopLevelPages(stack)
                TopLevelScaffold(pages.selected(), onSelect = pages::show) {
                    TopLevelPager(pages, swipe = true, modifier = Modifier.testTag(PAGER)) { item ->
                        Text(item.name, Modifier.fillMaxSize())
                    }
                }
            }
        }

        compose.onNodeWithTag(PAGER).performTouchInput { swipeLeft() }
        compose.onNodeWithTag(topLevelTag(TopLevel.DRIVING)).assertIsSelected()
        compose.onNodeWithText(TopLevel.DRIVING.name).assertIsDisplayed()

        compose.onNodeWithTag(topLevelTag(TopLevel.RANGE)).performClick()
        compose.onNodeWithText(TopLevel.RANGE.name).assertIsDisplayed()
        compose.onNodeWithTag(topLevelTag(TopLevel.RANGE)).assertIsSelected()

        compose.runOnIdle { stack.add(Screen.Consumption) }
        compose.onNodeWithTag(topLevelTag(TopLevel.RANGE)).assertDoesNotExist()
    }

    private fun home(name: String) = compose.screenshot(name) {
        ModernTheme(darkTheme = false) {
            TopLevelScaffold(TopLevel.HOME, onSelect = {}) {
                ModernHomeScreen(
                    carName = "ZOE Ph2 R110/R135 (ZE50)",
                    connection = ConnectionState.CONNECTED,
                    status = HomeStatusState("64", 0.64f, "214", "91", "14.1", plugged = false),
                    groups = homeGroups(ScreenCatalog.all),
                    quick = ScreenCatalog.all.take(3),
                    news = "Now ZE50 enabled!",
                    menuItems = emptyList(),
                    onBluetoothClick = {},
                    onGroup = {},
                    onQuick = {},
                )
            }
        }
    }

    @Test
    @Config(qualifiers = PHONE)
    fun barOnAPhone() = home("TopLevel_Home_phone")

    @Test
    @Config(qualifiers = TABLET)
    fun railOnATablet() = home("TopLevel_Home_tablet")

    private companion object {
        const val PAGER = "pager"
    }
}
