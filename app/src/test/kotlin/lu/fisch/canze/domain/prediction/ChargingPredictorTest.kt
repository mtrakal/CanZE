package lu.fisch.canze.domain.prediction

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import lu.fisch.canze.actors.Battery
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.FakeObdRepository

class ChargingPredictorTest :
    ShouldSpec({
        /** Feeds one value of every field; the charger power last. */
        fun ChargingPredictor.feed(chargerPower: Double = 22.7, soc: Double = 40.0): Prediction? {
            onValue(PredictionField.USER_SOC, soc)
            onValue(PredictionField.AVERAGE_BATTERY_TEMPERATURE, 18.6)
            onValue(PredictionField.RANGE_ESTIMATE, 100.0)
            onValue(PredictionField.STATE_OF_HEALTH, 95.0)
            return onValue(PredictionField.AVAILABLE_CHARGING_POWER, chargerPower)
        }

        context("the prediction") {
            should("wait for every field and a charger power over 1 kW") {
                val predictor = ChargingPredictor(Car.ZOE_R90)

                predictor.onValue(PredictionField.USER_SOC, 40.0) shouldBe null
                predictor.onValue(PredictionField.STATE_OF_HEALTH, Double.NaN) shouldBe null
                predictor.feed(chargerPower = 0.5) shouldBe null
                // the next round: now charging
                predictor.feed().shouldNotBeNull()
            }

            should("run the battery model over 100 ticks of 288 s") {
                val prediction = ChargingPredictor(Car.ZOE_Q210).feed().shouldNotBeNull()

                prediction.batteryTemperature shouldBe 18
                prediction.stateOfCharge shouldBe 40
                prediction.chargerPower shouldBe 22
                prediction.rows shouldHaveSize 10
                prediction.rows.map { it.seconds } shouldBe (1..10).map { it * 10 * 288 }
                // range estimate scaled by the predicted state of charge
                prediction.rows.first().range.shouldNotBeNull()
            }

            should("clear the table when the charger stopped within the round") {
                val predictor = ChargingPredictor(Car.SPRING)
                predictor.onValue(PredictionField.AVAILABLE_CHARGING_POWER, 7.0)
                predictor.onValue(PredictionField.AVAILABLE_CHARGING_POWER, 0.0)
                predictor.onValue(PredictionField.USER_SOC, 40.0)
                predictor.onValue(PredictionField.AVERAGE_BATTERY_TEMPERATURE, 18.6)
                predictor.onValue(PredictionField.RANGE_ESTIMATE, 100.0)

                val prediction = predictor.onValue(PredictionField.STATE_OF_HEALTH, 95.0).shouldNotBeNull()

                prediction.chargerPower shouldBe null
                prediction.rows shouldBe emptyList()
            }

            should("not compute a range at 0 % state of charge") {
                ChargingPredictor(Car.ZOE_Q210).feed(soc = 0.0).shouldNotBeNull().rows.first().range shouldBe null
            }
        }

        context("the battery model") {
            should("use the limits and battery type of the car") {
                val r90 = Battery()
                ChargingPredictor(Car.ZOE_R90, r90)
                r90.dcPowerLowerLimit shouldBe 1.0
                r90.dcPowerUpperLimit shouldBe 20.0
                r90.getRawCapacity() shouldBe Battery().apply { setBatteryType(41) }.getRawCapacity()

                val spring = mockk<Battery>(relaxed = true)
                ChargingPredictor(Car.SPRING, spring)
                verify { spring.setBatteryType(26) }

                val q210 = Battery()
                ChargingPredictor(Car.ZOE_Q210, q210)
                q210.dcPowerUpperLimit shouldBe 40.0
            }

            should("shorten the tick when the battery is full early and lengthen it when it is not full") {
                val battery = mockk<Battery>(relaxed = true)
                var full = true
                every { battery.stateOfChargePerc } answers { if (full) 100.0 else 50.0 }
                val predictor = ChargingPredictor(Car.ZOE_Q210, battery)

                predictor.feed()
                verify(exactly = 100) { battery.iterateCharging(288) }
                predictor.feed()
                verify(exactly = 100) { battery.iterateCharging(72) }
                predictor.feed()
                verify(exactly = 100) { battery.iterateCharging(18) }
                full = false
                predictor.feed()
                verify(exactly = 200) { battery.iterateCharging(18) }
                predictor.feed()
                verify(exactly = 100) { battery.iterateCharging(36) }
            }
        }

        context("the use case") {
            should("poll every field on its own every 10 s") {
                val obd = FakeObdRepository().apply { emit(mapOf("42e.0" to 40.0)) }

                val values = ObservePredictionUseCase(obd)().take(1).toList()

                values shouldBe listOf(PredictionValue(PredictionField.USER_SOC, 40.0))
                obd.observed shouldBe PredictionField.entries.map { listOf(it.sid) }
                obd.intervals shouldBe List(5) { 10_000 }
            }
        }
    })
