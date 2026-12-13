package lu.fisch.canze.ui.expert

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.ddt.EcuIdent
import lu.fisch.canze.domain.expert.ExpertBackup
import lu.fisch.canze.domain.expert.ExpertConfigUseCase
import lu.fisch.canze.domain.expert.ExpertFunctions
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

/** The expert mode with both functions read, one change picked and a backup; its buttons send intents. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ExpertScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val tcu = ExpertFunctions.TCU_SERVICES
    private val rlink = ExpertFunctions.R_LINK_PROJECTION

    private val sample = ExpertState(
        cards = listOf(
            ExpertCard(
                tcu,
                supported = true,
                record = ExpertConfigUseCase.bytes("5500100000"),
                status = ExpertStatus.Read,
                ident = EcuIdent("21", "BT2", "1607", "0600"),
                identified = true,
            ),
            ExpertCard(rlink, supported = true, record = ExpertConfigUseCase.bytes("24"), edits = mapOf(ExpertFunctions.ANDROID_AUTO to 1)),
            ExpertCard(
                ExpertFunctions.CLUSTER_DISTANCE_UNIT,
                supported = true,
                record = ExpertConfigUseCase.bytes("00"),
                status = ExpertStatus.Read,
                ident = EcuIdent("40", "020", "0601", "0A00"),
                identified = true,
            ),
            ExpertCard(ExpertFunctions.CLUSTER_CLOCK, supported = true, record = ExpertConfigUseCase.bytes("05"), identified = true),
            ExpertCard(ExpertFunctions.CLUSTER_LANGUAGE, supported = true, record = ExpertConfigUseCase.bytes("99")),
        ),
        backups = listOf(ExpertBackup("1", 0L, rlink.key, rlink.ecu, rlink.did, before = "24", after = "c4", restored = true)),
    )

    private fun shot(name: String, dark: Boolean = false, onIntent: (ExpertIntent) -> Unit = {}) = compose.screenshot(name, dark) {
        ModernTheme(darkTheme = dark) {
            val scheme = MaterialTheme.colorScheme
            ConnectionScaffold(
                context.getString(R.string.button_ExpertMode),
                ConnectionState.CONNECTED,
                onBack = {},
                onBluetoothClick = {},
                containerColor = scheme.surface,
                appBarColor = scheme.surface,
                onAppBarColor = scheme.onSurface,
            ) {
                ExpertScreen(sample, onIntent)
            }
        }
    }

    @Test
    fun light() {
        val intents = mutableListOf<ExpertIntent>()
        shot("ExpertModern", onIntent = { intents += it })

        compose.onAllNodesWithText(context.getString(R.string.expert_read)).onFirst().performScrollTo().performClick()
        assertEquals(listOf(ExpertIntent.Read(tcu.key)), intents)
    }

    @Test
    fun dark() {
        shot("ExpertModern_dark", dark = true)
    }
}
