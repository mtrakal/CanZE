package lu.fisch.canze.domain.demo

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeBetween
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import lu.fisch.canze.classes.Sid

class DemoScenarioTest :
    ShouldSpec({
        val lap = (0 until 600).map { it.toDouble() }

        should("stand still at the start of a lap and drive between 0 and 130 km/h") {
            DemoDrive.speed(10.0) shouldBe 0.0
            lap.forEach { DemoDrive.speed(it).shouldBeBetween(0.0, 130.0, 0.0) }
            lap.maxOf { DemoDrive.speed(it) }.shouldBeBetween(90.0, 130.0, 0.0)
        }

        should("draw power while accelerating and regenerate while slowing down") {
            lap.forEach { DemoDrive.power(it).shouldBeBetween(-35.0, 75.0, 0.0) }
            lap.maxOf { DemoDrive.power(it) }.shouldBeBetween(15.0, 75.0, 0.0)
            lap.minOf { DemoDrive.power(it) }.shouldBeBetween(-35.0, 0.0, 0.0)
        }

        should("give battery voltage and current whose product is the power (discharging negative)") {
            val t = 200.0
            val volt = DemoScenario.value(Sid.TractionBatteryVoltage, "V", (t * 1000).toLong()) ?: error("no voltage")
            val amps = DemoScenario.value(Sid.TractionBatteryCurrent, "A", (t * 1000).toLong()) ?: error("no current")

            volt.shouldBeBetween(340.0, 420.0, 0.0)
            -volt * amps / 1000 shouldBe (DemoDrive.power(t) plusOrMinus 1e-6)
        }

        should("keep the state of charge plausible and the real SOC above the usable one") {
            val user = DemoScenario.value(Sid.UserSoC, "%", 0) ?: error("no SOC")
            val real = DemoScenario.value(Sid.RealSoC, "%", 0) ?: error("no SOC")

            user shouldBe 80.0
            real shouldBe 83.5
            DemoDrive.userSoc(4.9 * 3600).shouldBeBetween(40.0, 42.0, 0.0)
        }

        should("spread the cell voltages a little around 3.85 V") {
            val cells = (16..400 step 16).map { DemoScenario.value(Sid.Preamble_CellVoltages1 + it, "V", 0) ?: error("no cell") }

            cells.forEach { it.shouldBeBetween(3.83, 3.87, 0.0) }
            cells.distinct().size shouldNotBe 1
        }

        should("fall back on the unit for unknown fields and give up on unknown units") {
            DemoScenario.value("7ec.629999.24", "°C", 0) shouldBe (22.0 plusOrMinus 1.2)
            DemoScenario.value("7ec.629999.24", "km/h", 100_000) shouldBe DemoDrive.speed(100.0)
            DemoScenario.value("7ec.629999.24", "", 0) shouldBe null
        }
    })
