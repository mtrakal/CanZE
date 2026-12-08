package lu.fisch.canze.ui.modern

import android.app.Application
import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.alldata.AllDataIntent
import lu.fisch.canze.ui.alldata.AllDataState
import lu.fisch.canze.ui.alldata.ModernAllDataScreen
import lu.fisch.canze.ui.components.ConnectionScaffold
import lu.fisch.canze.ui.elmtest.ElmTestState
import lu.fisch.canze.ui.elmtest.ModernElmTestScreen
import lu.fisch.canze.ui.fieldtest.FieldTestLine
import lu.fisch.canze.ui.fieldtest.FieldTestState
import lu.fisch.canze.ui.fieldtest.ModernFieldTestScreen
import lu.fisch.canze.ui.research.ModernResearchScreen
import lu.fisch.canze.ui.research.ResearchRow
import lu.fisch.canze.ui.research.ResearchState
import lu.fisch.canze.ui.screenshot
import lu.fisch.canze.ui.theme.modern.ModernTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The modern expert screens (all data, dongle test, research, field test) in light and dark. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernToolScreensScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private fun shot(name: String, @StringRes title: Int, dark: Boolean, content: @Composable () -> Unit) =
        compose.screenshot(name, dark) {
            ModernTheme(darkTheme = dark) {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(title),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) { content() }
            }
        }

    private val allData = AllDataState(
        ecus = listOf("AIRBAG", "TDB", "EVC"),
        selected = 2,
        log = "Query EVC (renault ID:7ec)\n7ec.622001.24,Battery temperature,24.0,°C\n7ec.622002.24,SOC,64.52,%\n",
    )

    private fun allData(name: String, dark: Boolean, state: AllDataState = allData, onIntent: (AllDataIntent) -> Unit = {}) =
        shot(name, R.string.title_activity_alldata, dark) { ModernAllDataScreen(state, onIntent) }

    /** The title says "All data" too: the button is the clickable one. */
    private fun allDataButton() = compose.onNode(hasText(context.getString(R.string.button_AllData)) and hasClickAction())

    @Test
    fun allDataLight() {
        val intents = mutableListOf<AllDataIntent>()
        allData("AllDataModern", dark = false, onIntent = { intents += it })
        allDataButton().performClick()
        assertEquals(listOf(AllDataIntent.Query), intents)
    }

    @Test
    fun allDataBusy() {
        allData("AllDataModern_busy_dark", dark = true, state = allData.copy(busy = true))
        allDataButton().assertIsNotEnabled()
    }

    private val elmLog = "\nSending initialisation sequence\nReceived expected result\n==========\nATZ: ELM327 v1.5\nATE0: OK\n"

    @Test
    fun elmTestLight() = shot("ElmTestModern", R.string.title_activity_elm_test, dark = false) { ModernElmTestScreen(ElmTestState(elmLog)) }

    @Test
    fun elmTestDark() = shot("ElmTestModern_dark", R.string.title_activity_elm_test, dark = true) { ModernElmTestScreen(ElmTestState(elmLog)) }

    private val research = ResearchState(
        listOf(
            ResearchRow("Odometer (km)", "12345"),
            ResearchRow("Real SOC (%)", "78,50"),
            ResearchRow("Speed (km/h)", ""),
            ResearchRow("VIN ()", "VF1AG000000000000"),
        ) + List(16) { ResearchRow() },
    )

    @Test
    fun researchLight() = shot("ResearchModern", R.string.title_activity_research, dark = false) { ModernResearchScreen(research, "7ec.623206.24") }

    @Test
    fun researchDark() = shot("ResearchModern_dark", R.string.title_activity_research, dark = true) { ModernResearchScreen(research, "7ec.623206.24") }

    private val fieldTest = FieldTestState(
        listOf(
            FieldTestLine("PEBTorque:120N·m\n", 1118),
            FieldTestLine("Minimum effective torque that can be requested to the electrical motor (EM):-80N.m\n", -745),
            FieldTestLine("Accelerator pedal position:35-\n", 35),
            FieldTestLine(),
        ),
    )

    @Test
    fun fieldTestLight() = shot("FieldTestModern", R.string.title_activity_fieldtest, dark = false) { ModernFieldTestScreen(fieldTest, "#Debug") }

    @Test
    fun fieldTestDark() = shot("FieldTestModern_dark", R.string.title_activity_fieldtest, dark = true) { ModernFieldTestScreen(fieldTest, "#Debug") }
}
