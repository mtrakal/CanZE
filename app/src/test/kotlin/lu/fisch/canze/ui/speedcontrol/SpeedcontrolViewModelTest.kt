package lu.fisch.canze.ui.speedcontrol

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.R
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.speedcontrol.ObserveSpeedcontrolUseCase

@OptIn(ExperimentalCoroutinesApi::class)
class SpeedcontrolViewModelTest :
    ShouldSpec({
        val texts = SpeedcontrolTexts(" km", " mi", " km/h", " mi/h", "yyyy-MM-dd HH:mm:ss")
        val locale = Locale.getDefault()
        val timeZone = TimeZone.getDefault()
        beforeTest {
            Dispatchers.setMain(UnconfinedTestDispatcher())
            Locale.setDefault(Locale.US)
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        }
        afterTest {
            Dispatchers.resetMain()
            Locale.setDefault(locale)
            TimeZone.setDefault(timeZone)
        }

        /** A ViewModel on a fake repository and a settable clock. */
        class Fixture(showDetails: Boolean = false, milesMode: Boolean = false) {
            val obd = FakeObdRepository()
            var clock = 0L
            val viewModel = SpeedcontrolViewModel(ObserveSpeedcontrolUseCase(obd), milesMode, texts, showDetails, sdk = 35) { clock }

            fun trip(distance: Double, at: Long) {
                clock = at
                obd.emit(mapOf(ObserveSpeedcontrolUseCase.TRIP_METER_B to distance))
            }
        }

        should("show the layout texts before the start") {
            val state = Fixture().viewModel.state.value

            state.speed shouldBe "-"
            state.unit shouldBe null
            state.log shouldBe ""
            state.details shouldBe SpeedDetails.Text("")
        }

        should("start on a tap and log the last speed") {
            runTest {
                val fixture = Fixture()
                val viewModel = fixture.viewModel
                val collecting = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }

                viewModel.onIntent(SpeedcontrolIntent.Start)
                viewModel.state.value.speed shouldBe "..."
                viewModel.state.value.unit shouldBe " km/h"
                viewModel.state.value.log shouldBe ""

                fixture.trip(100.0, 1_000)
                viewModel.state.value.details shouldBe SpeedDetails.Message(R.string.message_gotfirst)
                fixture.trip(100.0, 1_100)
                viewModel.state.value.details shouldBe SpeedDetails.Message(R.string.message_waitsecond)
                fixture.trip(100.1, 2_000)
                viewModel.state.value.details shouldBe SpeedDetails.Message(R.string.message_gotsecond)
                fixture.trip(101.1, 62_000)
                viewModel.state.value.speed shouldBe "60"
                // on the master branch the details are cleared
                viewModel.state.value.details shouldBe SpeedDetails.Text("")

                fixture.clock = 0
                viewModel.onIntent(SpeedcontrolIntent.Start)
                viewModel.state.value.log shouldBe "1970-01-01 00:00:00: 60 km/h\n"
                viewModel.state.value.speed shouldBe "..."
                collecting.cancel()
            }
        }

        should("show the details line outside master") {
            runTest {
                val fixture = Fixture(showDetails = true, milesMode = true)
                val viewModel = fixture.viewModel
                val collecting = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }

                viewModel.onIntent(SpeedcontrolIntent.Start)
                fixture.trip(100.0, 1_000)
                fixture.trip(100.1, 2_000)
                fixture.trip(101.1, 62_000)

                viewModel.state.value.details shouldBe SpeedDetails.Text(
                    "Distance:1.00 mi - Time:00:00:02 > 00:01:02 = 00:01:00 - Speed:0.00 mi/h - SpeedCalc:0.00 mi/h - SDK:35",
                )
                viewModel.state.value.unit shouldBe " mi/h"
                collecting.cancel()
            }
        }

        should("format the time as SpeedcontrolActivity") {
            SpeedcontrolViewModel.timeToStr(999) shouldBe "00:00:00"
            SpeedcontrolViewModel.timeToStr(3_723_000) shouldBe "01:02:03"
            SpeedcontrolViewModel.timeToStr(360_000_000) shouldBe "100:00:00"
        }
    })
