package lu.fisch.canze.domain.speedcontrol

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.speedcontrol.AverageSpeedMeter.Update

class AverageSpeedMeterTest :
    ShouldSpec({
        val tolerance = 1e-9

        context("the meter") {
            should("do nothing before the start") {
                AverageSpeedMeter().onTripMeter(10.0, 1_000) shouldBe null
            }

            should("measure as SpeedcontrolActivity") {
                val meter = AverageSpeedMeter()
                meter.start()

                meter.onTripMeter(100.0, 1_000) shouldBe Update.GotFirst
                meter.onTripMeter(100.0, 1_100) shouldBe Update.WaitSecond
                // the clock starts when the trip meter changes
                meter.onTripMeter(100.1, 2_000) shouldBe Update.GotSecond

                // changed: distance over time, 1 km in 60 s = 60 km/h
                val changed = meter.onTripMeter(101.1, 62_000).shouldBeInstanceOf<Update.Measuring>()
                changed.averageSpeed shouldBe (60.0 plusOrMinus tolerance)
                changed.distance shouldBe (1.0 plusOrMinus tolerance)
                changed.speedCalc shouldBe 0.0

                // unchanged: interpolated with the real speed, 72 km/h for 10 s = 0.2 km
                meter.onSpeed(72.0)
                val interpolated = meter.onTripMeter(101.1, 72_000).shouldBeInstanceOf<Update.Measuring>()
                interpolated.averageSpeed shouldBe (1.2 * 3_600_000.0 / 70_000 plusOrMinus tolerance)
                interpolated.speedCalc shouldBe interpolated.averageSpeed
                interpolated.timeStart shouldBe 2_000L
                interpolated.timeEnd shouldBe 72_000L
            }

            should("show nothing while interpolating below 100 m") {
                val meter = AverageSpeedMeter()
                meter.start()
                meter.onTripMeter(100.0, 1_000)
                meter.onTripMeter(100.1, 2_000)
                meter.onSpeed(50.0)

                meter.onTripMeter(100.1, 3_000).shouldBeInstanceOf<Update.Measuring>().averageSpeed shouldBe null
            }

            should("wait for a first value again after a restart") {
                val meter = AverageSpeedMeter()
                meter.start()
                meter.onTripMeter(100.0, 1_000)
                meter.onTripMeter(100.1, 2_000)

                meter.start()

                meter.onTripMeter(100.2, 3_000) shouldBe Update.GotFirst
            }
        }

        context("the use case") {
            should("poll both fields every 100 ms") {
                val obd = FakeObdRepository().apply {
                    emit(mapOf(ObserveSpeedcontrolUseCase.TRIP_METER_B to 12.5, ObserveSpeedcontrolUseCase.REAL_SPEED to 40.0))
                }

                val events = ObserveSpeedcontrolUseCase(obd)().take(2).toList()

                events shouldBe listOf(SpeedcontrolEvent.TripMeter(12.5), SpeedcontrolEvent.Speed(40.0))
                obd.observed shouldBe listOf(listOf("7ec.6233de.24"), listOf("5d7.0"))
                obd.intervals shouldBe listOf(100, 100)
            }
        }
    })
