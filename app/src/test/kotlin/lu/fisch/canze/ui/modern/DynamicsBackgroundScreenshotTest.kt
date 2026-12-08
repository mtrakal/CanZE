package lu.fisch.canze.ui.modern

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import lu.fisch.canze.ui.PHONE
import lu.fisch.canze.ui.SCREENSHOTS
import lu.fisch.canze.ui.theme.modern.ModernTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The driving header background on the whole scale (blue, green, yellow, red, purple) and without data, light and dark. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class DynamicsBackgroundScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun scale(name: String, dark: Boolean) {
        compose.setContent {
            ModernTheme(darkTheme = dark) {
                Column(
                    Modifier
                        .background(MaterialTheme.colorScheme.background)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0f, 1f, 2f, 3f, 4f, null).forEach { dynamics ->
                        DynamicsBackground(dynamics, Modifier.fillMaxWidth().height(96.dp)) {
                            Text(dynamics?.toString() ?: "-", style = ModernTheme.type.valueLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("$SCREENSHOTS/$name.png")
    }

    @Test
    fun light() = scale("DynamicsBackground_light", dark = false)

    @Test
    fun dark() = scale("DynamicsBackground_dark", dark = true)
}
