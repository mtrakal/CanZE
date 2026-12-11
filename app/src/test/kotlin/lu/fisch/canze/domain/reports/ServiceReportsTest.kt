package lu.fisch.canze.domain.reports

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

/** The verdicts of the reports at their limits. */
class ServiceReportsTest :
    ShouldSpec({
        fun battery(soh: Double, cells: List<Double> = emptyList()) = BatteryReport(
            stateOfHealth = soh,
            realSoc = Double.NaN,
            packVoltage = Double.NaN,
            cells = cells,
            cellCount = 96,
            balancingCells = 0,
            maxChargePower = Double.NaN,
            averageTemperature = Double.NaN,
            batteryKm = Double.NaN,
            lifetimeKwh = Double.NaN,
            fullCharges = Double.NaN,
            partialCharges = Double.NaN,
            serial = "",
        )

        should("rate the state of health") {
            battery(90.0).sohVerdict shouldBe SohVerdict.GOOD
            battery(89.0).sohVerdict shouldBe SohVerdict.FAIR
            battery(80.0).sohVerdict shouldBe SohVerdict.FAIR
            battery(79.0).sohVerdict shouldBe SohVerdict.DEGRADED
            battery(0.0).sohVerdict shouldBe SohVerdict.UNKNOWN
            battery(Double.NaN).sohVerdict shouldBe SohVerdict.UNKNOWN
        }

        should("rate the cell spread") {
            battery(Double.NaN).spreadVerdict shouldBe SpreadVerdict.UNKNOWN
            battery(Double.NaN, listOf(4.0, 4.029)).spreadVerdict shouldBe SpreadVerdict.EXCELLENT
            battery(Double.NaN, listOf(4.0, 4.059)).spreadVerdict shouldBe SpreadVerdict.ACCEPTABLE
            battery(Double.NaN, listOf(4.0, 4.061)).spreadVerdict shouldBe SpreadVerdict.HIGH
        }

        should("rate the 12 V voltage") {
            fun aux(v: Double) = AuxReport(v, Double.NaN, Double.NaN, Double.NaN, Double.NaN).verdict
            aux(14.1) shouldBe AuxVerdict.CHARGING
            aux(13.2) shouldBe AuxVerdict.CHARGING
            aux(12.6) shouldBe AuxVerdict.RESTING_OK
            aux(12.0) shouldBe AuxVerdict.LOW
            aux(11.5) shouldBe AuxVerdict.CRITICAL
            aux(Double.NaN) shouldBe AuxVerdict.UNKNOWN
        }

        should("compare the odometers") {
            fun odo(evc: Double, cluster: Double) =
                OdometerReport(evc, cluster, Double.NaN, Double.NaN, Double.NaN, Double.NaN).verdict
            odo(50_000.0, 50_100.0) shouldBe OdometerVerdict.AGREE
            odo(50_000.0, 80_500.0) shouldBe OdometerVerdict.MILES_AS_KM
            odo(50_000.0, 31_000.0) shouldBe OdometerVerdict.KM_AS_MILES
            odo(50_000.0, 60_000.0) shouldBe OdometerVerdict.CLUSTER_HIGHER
            odo(50_000.0, 45_000.0) shouldBe OdometerVerdict.CLUSTER_LOWER
            odo(Double.NaN, 45_000.0) shouldBe OdometerVerdict.UNKNOWN
        }

        should("know the distance unit") {
            OdometerReport(1.0, 1.0, 0.0, 0.0, 0.0, 0.0).miles shouldBe false
            OdometerReport(1.0, 1.0, 16.0, 0.0, 0.0, 0.0).miles shouldBe true
            OdometerReport(1.0, 1.0, 3.0, 0.0, 0.0, 0.0).miles shouldBe null
        }
    })
