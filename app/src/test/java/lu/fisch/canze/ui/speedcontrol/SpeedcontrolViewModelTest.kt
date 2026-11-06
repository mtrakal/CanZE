package lu.fisch.canze.ui.speedcontrol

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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SpeedcontrolViewModelTest {
    private val obd = FakeObdRepository()
    private val texts = SpeedcontrolTexts(" km", " mi", " km/h", " mi/h", "yyyy-MM-dd HH:mm:ss")
    private var clock = 0L
    private lateinit var locale: Locale
    private lateinit var timeZone: TimeZone

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        locale = Locale.getDefault()
        timeZone = TimeZone.getDefault()
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        Locale.setDefault(locale)
        TimeZone.setDefault(timeZone)
    }

    private fun viewModel(showDetails: Boolean = false, milesMode: Boolean = false) =
        SpeedcontrolViewModel(ObserveSpeedcontrolUseCase(obd), milesMode, texts, showDetails, sdk = 35) { clock }

    private fun trip(distance: Double, at: Long) {
        clock = at
        obd.emit(mapOf(ObserveSpeedcontrolUseCase.TRIP_METER_B to distance))
    }

    @Test
    fun theLayoutTextsBeforeTheStart() {
        val state = viewModel().state.value

        assertEquals("-", state.speed)
        assertEquals(null, state.unit)
        assertEquals("", state.log)
        assertEquals(SpeedDetails.Text(""), state.details)
    }

    @Test
    fun aTapStartsAndLogsTheLastSpeed() = runTest {
        val viewModel = viewModel()
        val collecting = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }

        viewModel.onIntent(SpeedcontrolIntent.Start)
        assertEquals("...", viewModel.state.value.speed)
        assertEquals(" km/h", viewModel.state.value.unit)
        assertEquals("", viewModel.state.value.log)

        trip(100.0, 1_000)
        assertEquals(SpeedDetails.Message(R.string.message_gotfirst), viewModel.state.value.details)
        trip(100.0, 1_100)
        assertEquals(SpeedDetails.Message(R.string.message_waitsecond), viewModel.state.value.details)
        trip(100.1, 2_000)
        assertEquals(SpeedDetails.Message(R.string.message_gotsecond), viewModel.state.value.details)
        trip(101.1, 62_000)
        assertEquals("60", viewModel.state.value.speed)
        // on the master branch the details are cleared
        assertEquals(SpeedDetails.Text(""), viewModel.state.value.details)

        clock = 0
        viewModel.onIntent(SpeedcontrolIntent.Start)
        assertEquals("1970-01-01 00:00:00: 60 km/h\n", viewModel.state.value.log)
        assertEquals("...", viewModel.state.value.speed)
        collecting.cancel()
    }

    @Test
    fun theDetailsLineOutsideMaster() = runTest {
        val viewModel = viewModel(showDetails = true, milesMode = true)
        val collecting = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }

        viewModel.onIntent(SpeedcontrolIntent.Start)
        trip(100.0, 1_000)
        trip(100.1, 2_000)
        trip(101.1, 62_000)

        assertEquals(
            SpeedDetails.Text("Distance:1.00 mi - Time:00:00:02 > 00:01:02 = 00:01:00 - Speed:0.00 mi/h - SpeedCalc:0.00 mi/h - SDK:35"),
            viewModel.state.value.details,
        )
        assertEquals(" mi/h", viewModel.state.value.unit)
        collecting.cancel()
    }

    @Test
    fun timeToStr_asSpeedcontrolActivity() {
        assertEquals("00:00:00", SpeedcontrolViewModel.timeToStr(999))
        assertEquals("01:02:03", SpeedcontrolViewModel.timeToStr(3_723_000))
        assertEquals("100:00:00", SpeedcontrolViewModel.timeToStr(360_000_000))
    }
}
