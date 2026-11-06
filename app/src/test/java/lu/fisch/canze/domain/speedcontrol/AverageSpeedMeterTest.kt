package lu.fisch.canze.domain.speedcontrol

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.speedcontrol.AverageSpeedMeter.Update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AverageSpeedMeterTest {

    @Test
    fun beforeTheStartNothingHappens() {
        assertNull(AverageSpeedMeter().onTripMeter(10.0, 1_000))
    }

    @Test
    fun measuresAsSpeedcontrolActivity() {
        val meter = AverageSpeedMeter()
        meter.start()

        assertEquals(Update.GotFirst, meter.onTripMeter(100.0, 1_000))
        assertEquals(Update.WaitSecond, meter.onTripMeter(100.0, 1_100))
        // the clock starts when the trip meter changes
        assertEquals(Update.GotSecond, meter.onTripMeter(100.1, 2_000))

        // changed: distance over time, 1 km in 60 s = 60 km/h
        val changed = meter.onTripMeter(101.1, 62_000) as Update.Measuring
        assertEquals(60.0, changed.averageSpeed!!, 1e-9)
        assertEquals(1.0, changed.distance, 1e-9)
        assertEquals(0.0, changed.speedCalc, 0.0)

        // unchanged: interpolated with the real speed, 72 km/h for 10 s = 0.2 km
        meter.onSpeed(72.0)
        val interpolated = meter.onTripMeter(101.1, 72_000) as Update.Measuring
        assertEquals(1.2 * 3_600_000.0 / 70_000, interpolated.averageSpeed!!, 1e-9)
        assertEquals(interpolated.averageSpeed!!, interpolated.speedCalc, 0.0)
        assertEquals(2_000L, interpolated.timeStart)
        assertEquals(72_000L, interpolated.timeEnd)
    }

    @Test
    fun interpolationShowsNothingBelow100m() {
        val meter = AverageSpeedMeter()
        meter.start()
        meter.onTripMeter(100.0, 1_000)
        meter.onTripMeter(100.1, 2_000)
        meter.onSpeed(50.0)

        val update = meter.onTripMeter(100.1, 3_000) as Update.Measuring

        assertNull(update.averageSpeed)
    }

    @Test
    fun aRestartWaitsForAFirstValueAgain() {
        val meter = AverageSpeedMeter()
        meter.start()
        meter.onTripMeter(100.0, 1_000)
        meter.onTripMeter(100.1, 2_000)

        meter.start()

        assertEquals(Update.GotFirst, meter.onTripMeter(100.2, 3_000))
    }

    @Test
    fun theUseCasePollsBothFieldsEvery100ms() = runBlocking {
        val obd = FakeObdRepository()
        obd.emit(mapOf(ObserveSpeedcontrolUseCase.TRIP_METER_B to 12.5, ObserveSpeedcontrolUseCase.REAL_SPEED to 40.0))

        val events = ObserveSpeedcontrolUseCase(obd)().take(2).toList()

        assertEquals(listOf(SpeedcontrolEvent.TripMeter(12.5), SpeedcontrolEvent.Speed(40.0)), events)
        assertEquals(listOf(listOf("7ec.6233de.24"), listOf("5d7.0")), obd.observed)
        assertEquals(listOf(100, 100), obd.intervals)
    }
}
