package lu.fisch.canze.ui.theme

import android.app.Application
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.news.News
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.battery.BatteryScreen
import lu.fisch.canze.ui.battery.BatteryState
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.home.HomeContent
import lu.fisch.canze.ui.home.HomeMenu
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.preview.DynamicPreviewSchemes
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Material You with a fixed stand-in for the wallpaper colours: the main menu and the battery screen, light and dark. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class DynamicThemeScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun home(name: String, dark: Boolean) = compose.screenshot(name, dark, DynamicPreviewSchemes.of(dark)) {
        HomeContent(
            icon = R.mipmap.ic_launcher,
            connection = ConnectionState.CONNECTING,
            menuItems = emptyList(),
            pages = listOf(HomeMenu.main()),
            pagerState = rememberPagerState { 1 },
            news = News("Now ZE50 enabled!", isHtml = false),
            busyPage = null,
            onBluetoothClick = {},
            onOpen = {},
            onLink = {},
        )
    }

    private fun battery(name: String, dark: Boolean) = compose.screenshot(name, dark, DynamicPreviewSchemes.of(dark)) {
        val title = RuntimeEnvironment.getApplication().getString(R.string.title_activity_battery)
        ConnectionScaffold(title, ConnectionState.CONNECTED, onBack = {}, onBluetoothClick = {}) {
            BatteryScreen(BatteryState(Car.SPRING), onIntent = {}, debugText = "#Debug", pollFields = false)
        }
    }

    @Test
    fun homeLight() = home("dynamic_HomeScreen_main", dark = false)

    @Test
    fun homeDark() = home("dynamic_HomeScreen_main_dark", dark = true)

    @Test
    fun batteryLight() = battery("dynamic_BatteryScreen", dark = false)

    @Test
    fun batteryDark() = battery("dynamic_BatteryScreen_dark", dark = true)
}
