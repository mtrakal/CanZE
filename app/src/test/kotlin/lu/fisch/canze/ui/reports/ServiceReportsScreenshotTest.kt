package lu.fisch.canze.ui.reports

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import lu.fisch.canze.R
import lu.fisch.canze.domain.connection.ConnectionState
import lu.fisch.canze.domain.reports.AuxReport
import lu.fisch.canze.domain.reports.BatteryReport
import lu.fisch.canze.domain.reports.OdometerReport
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

/** The service reports with all three read; the read buttons send intents. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = PHONE)
class ServiceReportsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private val sample = ServiceReportsState(
        supported = true,
        battery = BatteryReport(
            stateOfHealth = 86.0,
            realSoc = 64.2,
            packVoltage = 372.5,
            cells = List(96) { 3.880 + (it % 7) * 0.006 },
            cellCount = 96,
            balancingCells = 1,
            maxChargePower = 21.4,
            averageTemperature = 14.0,
            batteryKm = 96_120.0,
            lifetimeKwh = 15_311.0,
            fullCharges = 380.0,
            partialCharges = 1_502.0,
            serial = "2101234567",
        ),
        aux = AuxReport(voltage = 14.12, dcDcVoltage = 14.1, dcDcCurrent = 18.0, dcDcLoad = 27.0, voltageSetpoint = 14.2),
        odometer = OdometerReport(
            evcKm = 96_410.0,
            clusterKm = 155_200.0,
            unit = OdometerReport.UNIT_KM,
            batteryKm = 96_120.0,
            beforeAbsToClusterKm = Double.NaN,
            beforeClusterToAbsKm = Double.NaN,
        ),
    )

    private fun shot(name: String, dark: Boolean = false, onIntent: (ServiceReportsIntent) -> Unit = {}) = compose.screenshot(name, dark) {
        ModernTheme(darkTheme = dark) {
            val scheme = MaterialTheme.colorScheme
            ConnectionScaffold(
                context.getString(R.string.button_ServiceReports),
                ConnectionState.CONNECTED,
                onBack = {},
                onBluetoothClick = {},
                containerColor = scheme.surface,
                appBarColor = scheme.surface,
                onAppBarColor = scheme.onSurface,
            ) {
                ServiceReportsScreen(sample, onIntent)
            }
        }
    }

    @Test
    fun light() {
        val intents = mutableListOf<ServiceReportsIntent>()
        shot("ServiceReportsModern", onIntent = { intents += it })

        compose.onAllNodesWithText(context.getString(R.string.reports_run)).onFirst().performScrollTo().performClick()
        assertEquals(listOf(ServiceReportsIntent.Run(ReportKind.BATTERY)), intents)
    }

    @Test
    fun dark() {
        shot("ServiceReportsModern_dark", dark = true)
    }

    @Test
    fun reportText() {
        val text = reportText("Odometer", listOf(ReportRow("EVC", "1 km"), ReportRow("Cluster", "2 km", "higher")))
        assertEquals(listOf("CanZE: Odometer", "EVC: 1 km", "Cluster: 2 km (higher)", ""), text.lines())
    }
}
