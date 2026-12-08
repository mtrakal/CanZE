package lu.fisch.canze.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.screenshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Buttons (compare with `xml/DtcActivity.png`) and progress bars (`xml/BrakingActivity.png`). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ViewComponentsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Composable
    private fun Sheet() = ConnectionScaffold("Components", ConnectionState.CONNECTED, {}, {}) {
        Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row {
                ViewText("AIRBAG", Modifier.weight(1f))
                CanzeButton("Query", {}, Modifier.weight(1f))
                CanzeButton("Clear", {}, Modifier.weight(1f))
            }
            ViewText("Requested Torque")
            CanzeProgressBar(1024, 2048, BarStyle.CANZE)
            CanzeProgressBar(1500, 2048, BarStyle.GREEN)
            CanzeProgressBar(700, 2048, BarStyle.RED)
            CanzeProgressBar(1800, 2048, BarStyle.ACCEL)
            CanzeProgressBar(900, 2048, BarStyle.DECEL)
            CanzeProgressBar(500, 2048, BarStyle.DECEL_AIM, height = 9.dp)
            CanzeProgressBar(500, 2048, BarStyle.DECEL_AIM_RIGHT, height = 9.dp)
        }
    }

    @Test
    fun light() = compose.screenshot("components") { Sheet() }

    @Test
    fun dark() = compose.screenshot("components_dark", darkTheme = true) { Sheet() }
}
