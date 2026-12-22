package lu.fisch.canze.ui.busrecord

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.components.ConnectionScaffold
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

/** The bus recorder while recording, an id changed after the last mark; the mark button sends its intent. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class BusRecorderScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private fun shot(name: String, dark: Boolean = false, onIntent: (BusRecorderIntent) -> Unit = {}) = compose.screenshot(name, dark) {
        ModernTheme(darkTheme = dark) {
            val scheme = MaterialTheme.colorScheme
            ConnectionScaffold(
                context.getString(R.string.button_BusRecorder),
                ConnectionState.CONNECTED,
                onBack = {},
                onBluetoothClick = {},
                containerColor = scheme.surface,
                appBarColor = scheme.surface,
                onAppBarColor = scheme.onSurface,
            ) {
                BusRecorderScreen(previewState(), onIntent)
            }
        }
    }

    @Test
    fun light() {
        val intents = mutableListOf<BusRecorderIntent>()
        shot("BusRecorderModern", onIntent = { intents += it })

        compose.onNodeWithText(context.getString(R.string.bus_mark, 3)).performClick()
        assertEquals(listOf(BusRecorderIntent.Mark), intents)
    }

    @Test
    fun dark() {
        shot("BusRecorderModern_dark", dark = true)
    }
}
