package lu.fisch.canze.androidauto

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.domain.battery.BatteryStatus
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.driving.eco.EcoState
import lu.fisch.canze.ui.battery.BatteryState
import lu.fisch.canze.ui.charging.ChargingState
import lu.fisch.canze.ui.driving.DrivingEco
import lu.fisch.canze.ui.driving.DrivingState
import lu.fisch.canze.ui.driving.TripDisplay

class AaDashboardTest :
    ShouldSpec({
        var locale = Locale.getDefault()
        beforeTest {
            locale = Locale.getDefault()
            Locale.setDefault(Locale.US)
        }
        afterTest { Locale.setDefault(locale) }

        should("put the eco state first on the driving pane, then the values of the driving screen") {
            val state = DrivingState(
                consumption = "11.2",
                stateOfCharge = "72.0",
                rangeEstimate = "214",
                trip = TripDisplay.Values("15.9", "42.6", "6.8"),
                distanceToDestination = "38",
            )

            AaDashboard.driving(state, DrivingEco(EcoState.ECO, smoothedKw = 9.6)).rows shouldBe listOf(
                AaRow("9.6 kW", R.string.eco_state_eco),
                AaRow("11.2", R.string.label_InstantConsumption),
                AaRow("72.0", R.string.label_UserSOC),
                AaRow("214", R.string.label_Range),
                AaRow("15.9", R.string.label_TripConsumption),
                AaRow("38", R.string.label_DistToDest),
            )
        }

        should("show the battery values and the cell voltage range, dashes without a status") {
            val status = BatteryStatus(
                stateOfHealth = 91.0,
                realStateOfCharge = 76.04,
                userStateOfCharge = 72.0,
                cellVoltages = listOf(3.842, 3.861, Double.NaN, 3.85),
                moduleTemperatures = listOf(24.0, 26.0),
            )

            AaDashboard.battery(BatteryState(Car.ZOE_R90, status = status)).rows.map { it.title } shouldBe
                listOf("72.0", "76.0", "91", "3.842 – 3.861", "25.0")
            AaDashboard.battery(BatteryState(Car.ZOE_R90)).rows.map { it.title }.toSet() shouldBe setOf("-")
        }

        should("lead the charging pane with the DC power") {
            val pane = AaDashboard.charging(ChargingState(dcPower = "21.6", userSoc = "64.0", range = "168"))

            pane.title shouldBe R.string.button_Charging
            pane.rows.first() shouldBe AaRow("21.6", R.string.label_DcPwr)
        }
    })
