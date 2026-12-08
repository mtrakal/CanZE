package lu.fisch.canze.ui.tires

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.tires.TiresStatus
import lu.fisch.canze.domain.tires.Wheel
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.TABLET
import lu.fisch.canze.ui.components.ConnectionScaffold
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

/** The modern tires screen in light, dark, Material You and before the first value; ids and buttons send intents. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ModernTiresScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val sample = TiresState(
        status = TiresStatus(
            tpmsState = 1,
            misadaption = 1,
            states = mapOf(Wheel.FRONT_LEFT to 0, Wheel.FRONT_RIGHT to 0, Wheel.REAR_LEFT to 6, Wheel.REAR_RIGHT to 0),
            pressures = mapOf(Wheel.FRONT_LEFT to 2500, Wheel.FRONT_RIGHT to 2480, Wheel.REAR_LEFT to 1900, Wheel.REAR_RIGHT to 3499),
        ),
        ids = listOf("8A1B2C", "8A1B2D", "8A1B2E", "8A1B2F"),
        tpmsEnabled = true,
    )

    private fun shot(
        name: String,
        dark: Boolean = false,
        dynamicScheme: ColorScheme? = null,
        state: TiresState = sample,
        onIntent: (TiresIntent) -> Unit = {},
    ) = compose.screenshot(name, dark, dynamicScheme) {
        ModernTheme(darkTheme = dark, dynamicScheme = dynamicScheme) {
            val scheme = MaterialTheme.colorScheme
            ConnectionScaffold(
                context.getString(R.string.title_activity_tires),
                ConnectionState.CONNECTED,
                onBack = {},
                onBluetoothClick = {},
                containerColor = scheme.surface,
                appBarColor = scheme.surface,
                onAppBarColor = scheme.onSurface,
            ) {
                ModernTiresScreen(state, onIntent, debugText = "673.40")
            }
        }
    }

    @Test
    fun light() {
        val intents = mutableListOf<TiresIntent>()
        shot("TiresModern", onIntent = { intents += it })

        compose.onAllNodesWithTag(WHEEL_TAG).assertCountEquals(4)
        compose.onNodeWithText("2500").assertIsDisplayed()
        // ids are hex only, upper case, at most 6 characters
        compose.onNodeWithText("8A1B2C").performTextReplacement("ab12xyz99")
        compose.onNodeWithText(context.getString(R.string.button_TiresSwapFrontRear)).performScrollTo().performClick()
        assertEquals(listOf(TiresIntent.EditId(Wheel.FRONT_LEFT, "AB1299"), TiresIntent.Swap), intents)
    }

    @Test
    fun dark() = shot("TiresModern_dark", dark = true)

    @Test
    fun dynamic() = shot("TiresModern_dynamic", dynamicScheme = DynamicPreviewSchemes.of(false))

    /** Plan 4 (AD.4): the wheels stay front and rear as on the car. */
    @Test
    @Config(qualifiers = TABLET)
    fun tablet() = shot("TiresModern_tablet")

    @Test
    fun noData() {
        shot("TiresModern_nodata", state = TiresState())
        compose.onNodeWithText(context.getString(R.string.button_Tires_read)).assertIsNotEnabled()
    }
}
