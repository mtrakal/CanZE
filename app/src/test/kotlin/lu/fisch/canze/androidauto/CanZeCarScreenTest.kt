package lu.fisch.canze.androidauto

import android.app.Application
import android.os.Looper
import androidx.car.app.OnDoneCallback
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.testing.TestCarContext
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.ui.driving.FakeSettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The Android Auto screen: the welcome list without a connection, then the dashboards as panes with the other two as actions. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CanZeCarScreenTest {
    private val carContext = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())
    private val obd = FakeObdRepository()
    private val connected = MutableStateFlow(false)
    private val screen = CanZeCarScreen(
        carContext,
        AaDashboardSource(obd, FakeSettingsRepository(), { Car.ZOE_R90 }, milesMode = false),
        connected,
        demo = { false },
    )

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun welcomeWithoutConnectionOrData() {
        idle()

        assertTrue(screen.onGetTemplate() is ListTemplate)
    }

    @Test
    fun welcomeOffersConnectAgainAndTheDemoWithoutSendingToThePhone() {
        idle()

        val rows = requireNotNull((screen.onGetTemplate() as ListTemplate).singleList).items.map { it as Row }

        assertEquals(listOf("Connection status", "Connect again", "Demo"), rows.map { it.title.toString() })
        assertEquals("Connecting to the OBD dongle…", rows.first().texts.single().toString())
        assertTrue(rows.drop(1).all { it.onClickDelegate != null })
        assertTrue(rows.none { row -> row.texts.any { "app" in it.toString() } })
    }

    @Test
    fun withoutAChosenDongleOnlyTheDemo() {
        assertEquals(listOf(WelcomeRow.STATUS_NO_DONGLE, WelcomeRow.DEMO), CanZeCarScreen.welcomeRows(configured = false))
    }

    @Test
    fun drivingPaneWithTheOtherDashboardsAsActions() {
        connected.value = true
        obd.emit(mapOf(Sid.UserSoC to 72.0))
        idle()

        val template = screen.onGetTemplate() as PaneTemplate
        val pane = template.pane

        assertEquals("Driving", template.title.toString())
        assertTrue(pane.rows.size in 1..6)
        assertEquals(listOf("Battery", "Charging"), pane.actions.map { it.title.toString() })
    }

    @Test
    fun anActionSwitchesTheDashboard() {
        connected.value = true
        idle()

        val battery = (screen.onGetTemplate() as PaneTemplate).pane.actions.first()
        requireNotNull(battery.onClickDelegate).sendClick(object : OnDoneCallback {})
        idle()

        assertEquals("Battery", (screen.onGetTemplate() as PaneTemplate).title.toString())
    }
}
