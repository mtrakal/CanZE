package lu.fisch.canze.ui.home

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.home.HomeGroup
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.navigation.CatalogScreen
import lu.fisch.canze.ui.navigation.ScreenCatalog
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.theme.preview.DynamicPreviewSchemes
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The modern home screen in light, dark, Material You, before the first value and on a wide window. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernHomeScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val quick = ScreenCatalog.all.filter { it.key in listOf(ScreenCatalog.CONSUMPTION, ScreenCatalog.BRAKING, ScreenCatalog.AVERAGE_SPEED) }

    private fun shot(
        name: String,
        dark: Boolean = false,
        dynamicScheme: ColorScheme? = null,
        status: HomeStatusState = HomeStatusState("64", 0.64f, "214", "91", "14.1", plugged = false),
        onGroup: (HomeGroup) -> Unit = {},
        onQuick: (CatalogScreen) -> Unit = {},
    ) = compose.screenshot(name, dark, dynamicScheme) {
        ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
            ModernHomeScreen(
                carName = "ZOE Ph2 R110/R135 (ZE50)",
                connection = ConnectionState.CONNECTED,
                status = status,
                groups = homeGroups(ScreenCatalog.all),
                quick = quick,
                news = "Now ZE50 enabled!",
                menuItems = emptyList(),
                onBluetoothClick = {},
                onGroup = onGroup,
                onQuick = onQuick,
            )
        }
    }

    @Test
    fun light() {
        val groups = mutableListOf<HomeGroup>()
        val screens = mutableListOf<String>()
        shot("HomeModern", onGroup = { groups += it }, onQuick = { screens += it.key })

        compose.onNodeWithText(context.getString(R.string.home_group_diagnostics)).performClick()
        compose.onNodeWithText(context.getString(R.string.button_Braking)).performClick()
        assertEquals(listOf(HomeGroup.DIAGNOSTICS), groups)
        assertEquals(listOf(ScreenCatalog.BRAKING), screens)
    }

    @Test
    fun groupSheet() {
        val picked = mutableListOf<String>()
        val charging = homeGroups(ScreenCatalog.all).first { it.first == HomeGroup.CHARGING }
        compose.screenshot("HomeModern_group") {
            ModernTheme(darkTheme = false) { GroupList(charging.first, charging.second, onPick = { picked += it.key }) }
        }

        compose.onNodeWithText(context.getString(R.string.button_ChargingPrediction)).performClick()
        assertEquals(listOf(ScreenCatalog.CHARGING_PREDICTION), picked)
    }

    /** The icons take the colour of the theme: light on the dark sheet. */
    @Test
    fun groupSheetDark() {
        val charging = homeGroups(ScreenCatalog.all).first { it.first == HomeGroup.CHARGING }
        compose.screenshot("HomeModern_group_dark", darkTheme = true) {
            ModernTheme(darkTheme = true) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) { GroupList(charging.first, charging.second, onPick = {}) }
            }
        }
    }

    @Test
    fun dark() = shot("HomeModern_dark", dark = true)

    @Test
    fun dynamic() = shot("HomeModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    @Test
    fun noData() = shot("HomeModern_nodata", status = HomeStatusState())

    @Test
    @Config(qualifiers = "w891dp-h411dp-xxhdpi")
    fun wide() = shot("HomeModern_wide")
}
