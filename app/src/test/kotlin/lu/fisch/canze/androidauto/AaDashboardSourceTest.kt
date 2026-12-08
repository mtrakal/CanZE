package lu.fisch.canze.androidauto

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.R
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.ui.driving.FakeSettingsRepository

@OptIn(ExperimentalCoroutinesApi::class)
class AaDashboardSourceTest :
    ShouldSpec({
        var locale = Locale.getDefault()
        beforeTest {
            Dispatchers.setMain(UnconfinedTestDispatcher())
            locale = Locale.getDefault()
            Locale.setDefault(Locale.US)
        }
        afterTest {
            Dispatchers.resetMain()
            Locale.setDefault(locale)
        }

        should("fill the charging pane from the phone's charging view model") {
            runTest {
                val obd = FakeObdRepository().apply { emit(mapOf(Sid.DcPowerIn to 21.6, Sid.UserSoC to 64.0)) }
                val source = AaDashboardSource(obd, FakeSettingsRepository(), { Car.ZOE_R90 }, milesMode = false)

                val pane = source.pane(AaPanel.CHARGING).first { it.rows.first().title != "-" }

                pane.title shouldBe R.string.button_Charging
                pane.rows.first() shouldBe AaRow("21.6", R.string.label_DcPwr)
                source.clear()
            }
        }

        should("poll the fields as in the background") {
            val background = mutableListOf<List<String>>()
            val obd = object : ObdRepository by FakeObdRepository() {
                override fun observeInBackground(fieldSids: List<String>, intervalMs: Int): Flow<Map<String, Double>> {
                    background += fieldSids
                    return flowOf(emptyMap())
                }
            }

            BackgroundObdRepository(obd).observe(listOf(Sid.UserSoC), 1_000).first()

            background shouldBe listOf(listOf(Sid.UserSoC))
        }
    })
