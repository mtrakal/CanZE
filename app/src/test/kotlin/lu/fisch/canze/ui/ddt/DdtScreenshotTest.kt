package lu.fisch.canze.ui.ddt

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.ddt.DdtArchiveEntry
import lu.fisch.canze.domain.ddt.DdtEcu
import lu.fisch.canze.domain.ddt.DdtReading
import lu.fisch.canze.domain.ddt.DdtRequest
import lu.fisch.canze.domain.ddt.DdtValue
import lu.fisch.canze.domain.ddt.EcuIdent
import lu.fisch.canze.domain.obd.EcuAddress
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

/** An opened ECU definition with one read answered, one refused and a command that is not sent. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class DdtScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val service = DdtRequest("Lecture Config Entretien", "220201", "620201")
    private val language = DdtRequest("Lecture Langue", "220101", "620101")
    private val sample = DdtState(
        ecu = DdtEcu(
            "TdB_X10_V1.12",
            EcuAddress("TDB", 0x743, 0x763),
            requests = listOf(
                service,
                language,
                DdtRequest("Ecriture Config Entretien", "2e0201000000", "6e0201", manual = true),
                DdtRequest("Reset", "1101", "5101"),
            ),
        ),
        writable = setOf("Ecriture Config Entretien"),
        readings = mapOf(
            service.name to DdtReading.Values(mapOf("Intervalle km" to DdtValue.Number(15_000.0, "km"), "Intervalle jours" to DdtValue.Number(365.0, "j"))),
            language.name to DdtReading.Failed("7f2231 request out of range"),
        ),
    )

    @Test
    fun light() {
        val intents = mutableListOf<DdtIntent>()
        compose.screenshot("DdtModern", false) {
            ModernTheme {
                val scheme = MaterialTheme.colorScheme
                ConnectionScaffold(
                    context.getString(R.string.button_Ddt),
                    ConnectionState.CONNECTED,
                    onBack = {},
                    onBluetoothClick = {},
                    containerColor = scheme.surface,
                    appBarColor = scheme.surface,
                    onAppBarColor = scheme.onSurface,
                ) {
                    DdtScreen(sample, onIntent = { intents += it }, onPick = {})
                }
            }
        }

        compose.onNodeWithText(context.getString(R.string.ddt_open)).performClick()
        assertEquals(emptyList<DdtIntent>(), intents)
    }

    @Test
    fun archive() {
        val intents = mutableListOf<DdtIntent>()
        val entries = listOf(
            DdtArchiveEntry("ABS_x52.json", "ABS_x52", "ABS", listOf("x52")),
            DdtArchiveEntry("BMS_X10Ph2.json", "BMS_X10Ph2", "Batterie", listOf("x10Ph2")),
            DdtArchiveEntry("TdB_X10_V1.12.json", "TdB_X10_V1.12", "Tableau de bord", listOf("x10")),
        )
        compose.screenshot("DdtArchiveModern", false) {
            ModernTheme {
                DdtScreen(DdtState(archive = "ecu.zip", entries = entries), onIntent = { intents += it }, onPick = {})
            }
        }

        compose.onNodeWithText("TdB_X10_V1.12").performClick()
        assertEquals(listOf<DdtIntent>(DdtIntent.OpenEntry("TdB_X10_V1.12.json")), intents)
    }

    @Test
    fun archiveOfTheCar() {
        val tcu = EcuIdent("21", "BT2", "1607", "0600")
        val tdb = EcuIdent("40", "020", "0601", "0A00")
        val entries = listOf(
            DdtArchiveEntry("TCU_GEN2.5_v3.3.json", "TCU_GEN2.5_v3.3", "TCU", listOf("x10"), "77", listOf(tcu)),
            DdtArchiveEntry("TCU_GEN2_V3.2.json", "TCU_GEN2_V3.2", "TCU", listOf("x10"), "77", listOf(tcu.copy(soft = "1500"))),
            DdtArchiveEntry("TdB_X10_V1.12.json", "TdB_X10_V1.12", "Tableau de bord", listOf("x10"), "51", listOf(tdb.copy(version = "0B00"))),
        )
        val state = DdtState(archive = "ecu.zip", entries = entries, car = mapOf("77" to tcu, "51" to tdb), onlyCar = true)
        compose.screenshot("DdtArchiveCarModern", false) {
            ModernTheme { DdtScreen(state, onIntent = {}, onPick = {}) }
        }
    }
}
