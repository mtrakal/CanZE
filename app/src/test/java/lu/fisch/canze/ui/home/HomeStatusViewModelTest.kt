package lu.fisch.canze.ui.home

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.domain.home.HomeStatus
import lu.fisch.canze.domain.home.ObserveHomeStatusUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FieldCatalog

@OptIn(ExperimentalCoroutinesApi::class)
class HomeStatusViewModelTest :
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

        fun catalog(vararg sids: String): FieldCatalog = mockk { every { exists(any()) } answers { firstArg<String>() in sids } }

        should("format the card and show dashes without values") {
            HomeStatusViewModel.stateOf(HomeStatus(userSoc = 64.4, range = 152.6, stateOfHealth = 93.0, auxVoltage = 14.12, plugged = true)) shouldBe
                HomeStatusState("64", 0.644f, "153", "93", "14.1", plugged = true)
            HomeStatusViewModel.stateOf(HomeStatus()) shouldBe HomeStatusState()
        }

        should("read each value from the first field the car has, the plug as in or out") {
            runTest {
                // a car without the preferred SOH field (658.33) takes the EVC one
                val obd = FakeObdRepository().apply { emit(mapOf("42e.0" to 80.0, "7ec.623206.24" to 91.0, "654.2" to 0.0)) }
                val catalog = catalog("42e.0", "654.42", "7ec.623206.24", "7ec.622005.24", "654.2")

                val status = ObserveHomeStatusUseCase(obd, catalog)().first()

                status shouldBe HomeStatus(userSoc = 80.0, stateOfHealth = 91.0, plugged = false)
            }
        }

        should("follow the use case") {
            runTest {
                val obd = FakeObdRepository().apply { emit(mapOf("42e.0" to 50.0)) }

                val state = HomeStatusViewModel(ObserveHomeStatusUseCase(obd, catalog("42e.0"))).state.first { it.userSoc != HomeStatusState.DASH }

                state.userSoc shouldBe "50"
                state.socFraction shouldBe 0.5f
            }
        }
    })
