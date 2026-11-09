package lu.fisch.canze.ui.home

import android.app.Application
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.R
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.news.News
import lu.fisch.canze.ui.screenshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The tabs of the main menu with their Compose app bar: compare with
 * `xml/MainActivity_main|technical|experimental*.png`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h760dp-420dpi")
class HomeScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun capture(name: String, page: HomePage, dark: Boolean = false) = compose.screenshot(name, dark) {
        val pagerState = rememberPagerState { 1 }
        HomeContent(
            icon = R.mipmap.ic_launcher,
            connection = ConnectionState.CONNECTING,
            menuItems = emptyList(),
            pages = listOf(page),
            pagerState = pagerState,
            news = News("Now ZE50 enabled!", isHtml = false),
            busyPage = null,
            onBluetoothClick = {},
            onOpen = {},
            onLink = {},
        )
    }

    @Test
    fun main() = capture("HomeScreen_main", HomeMenu.main())

    @Test
    fun mainDark() = capture("HomeScreen_main_dark", HomeMenu.main(), dark = true)

    @Test
    fun technical() = capture("HomeScreen_technical", HomeMenu.technical(Car.SPRING))

    @Test
    fun experimental() = capture("HomeScreen_experimental", HomeMenu.experimental(branch = "debug"))
}
