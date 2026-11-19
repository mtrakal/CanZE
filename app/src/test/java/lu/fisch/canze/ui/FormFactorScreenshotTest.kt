package lu.fisch.canze.ui

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.summary.SummaryItem
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.home.HomeStatusState
import lu.fisch.canze.ui.home.ModernHomeScreen
import lu.fisch.canze.ui.home.homeGroups
import lu.fisch.canze.ui.navigation.ScreenCatalog
import lu.fisch.canze.ui.research.ModernResearchScreen
import lu.fisch.canze.ui.research.ResearchScreenSamples
import lu.fisch.canze.ui.research.ResearchViewModel
import lu.fisch.canze.ui.summary.ModernSummaryScreen
import lu.fisch.canze.ui.summary.SummaryRow
import lu.fisch.canze.ui.summary.SummaryState
import lu.fisch.canze.ui.theme.modern.ModernTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Plan 4 (AD.1): modern screens in the window sizes beyond the portrait phone – a phone in landscape,
 * an unfolded foldable, a tablet and a desktop window – as the baseline of the adaptive layouts.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class FormFactorScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun home(name: String) = compose.screenshot(name) {
        ModernTheme(darkTheme = false) {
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

    private fun summary(name: String) = compose.screenshot(name) {
        ModernTheme(darkTheme = false) {
            val scheme = MaterialTheme.colorScheme
            ConnectionScaffold(
                "Summary",
                ConnectionState.CONNECTED,
                onBack = {},
                onBluetoothClick = {},
                containerColor = scheme.surface,
                appBarColor = scheme.surface,
                onAppBarColor = scheme.onSurface,
            ) {
                ModernSummaryScreen(
                    SummaryState(
                        listOf(
                            SummaryRow(SummaryItem.USER_SOC, "64.5"),
                            SummaryRow(SummaryItem.RANGE, "152.0 km"),
                            SummaryRow(SummaryItem.REAL_SOC, "68.0"),
                            SummaryRow(SummaryItem.STATE_OF_HEALTH, "93.0"),
                            SummaryRow(SummaryItem.SPEED, "88.0 km/h"),
                            SummaryRow(SummaryItem.DC_POWER, "14.2 kW"),
                            SummaryRow(SummaryItem.TRIP_DISTANCE, "42.6 km"),
                            SummaryRow(SummaryItem.ODOMETER, "23456 km"),
                        ),
                    ),
                    debugText = "#Debug",
                )
            }
        }
    }

    @Test
    @Config(qualifiers = LANDSCAPE)
    fun homeLandscape() = home("FormFactor_Home_landscape")

    @Test
    @Config(qualifiers = FOLDABLE)
    fun homeFoldable() = home("FormFactor_Home_foldable")

    @Test
    @Config(qualifiers = TABLET)
    fun homeTablet() = home("FormFactor_Home_tablet")

    @Test
    @Config(qualifiers = DESKTOP)
    fun homeDesktop() = home("FormFactor_Home_desktop")

    @Test
    @Config(qualifiers = LANDSCAPE)
    fun summaryLandscape() = summary("FormFactor_Summary_landscape")

    @Test
    @Config(qualifiers = FOLDABLE)
    fun summaryFoldable() = summary("FormFactor_Summary_foldable")

    @Test
    @Config(qualifiers = TABLET)
    fun summaryTablet() = summary("FormFactor_Summary_tablet")

    @Test
    @Config(qualifiers = DESKTOP)
    fun summaryDesktop() = summary("FormFactor_Summary_desktop")

    /** Plan 4 (AD.4): the tiles of a tool screen in four columns. */
    @Test
    @Config(qualifiers = TABLET)
    fun researchTablet() = compose.screenshot("FormFactor_Research_tablet") {
        ModernTheme(darkTheme = false) {
            ModernResearchScreen(ResearchViewModel.stateOf(ResearchScreenSamples.fields, ResearchScreenSamples.values), debugText = "7ec.623206.24")
        }
    }
}
