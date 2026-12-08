package lu.fisch.canze.ui

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import lu.fisch.canze.ui.modern.ModernSelect
import lu.fisch.canze.ui.navigation.Screen
import lu.fisch.canze.ui.navigation.TopLevel
import lu.fisch.canze.ui.navigation.TopLevelPager
import lu.fisch.canze.ui.navigation.TopLevelPages
import lu.fisch.canze.ui.navigation.rememberTopLevelPages
import lu.fisch.canze.ui.theme.modern.ModernTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Plan 4 (AD.6): what the user set survives rotating or unfolding (the activity is recreated). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class StateRestorationTest {
    @get:Rule
    val compose = createComposeRule()

    private val restoration = StateRestorationTester(compose)

    @Test
    fun thePageOfTheMenuIsKept() {
        val stack = NavBackStack<NavKey>(Screen.Home)
        var pages: TopLevelPages? = null
        restoration.setContent {
            ModernTheme {
                val shown = rememberTopLevelPages(stack).also { pages = it }
                TopLevelPager(shown, swipe = true) { item -> Text(item.name, Modifier.fillMaxSize()) }
            }
        }
        compose.runOnIdle { pages?.show(TopLevel.RANGE) }
        compose.onNodeWithText(TopLevel.RANGE.name).assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText(TopLevel.RANGE.name).assertIsDisplayed()
    }

    @Test
    fun anOpenSelectStaysOpen() {
        restoration.setContent { ModernTheme { ModernSelect("Car", listOf("ZOE", "Twingo"), selected = 0, onSelect = {}) } }
        compose.onNodeWithText("ZOE").performClick()
        compose.onNodeWithText("Twingo").assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("Twingo").assertIsDisplayed()
    }
}
