package lu.fisch.canze.ui.charging

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.charging.ChargingTechValues
import lu.fisch.canze.domain.charging.EvseValues
import lu.fisch.canze.domain.charging.ObserveChargingTechUseCase
import lu.fisch.canze.domain.obd.FakeObdRepository

@OptIn(ExperimentalCoroutinesApi::class)
class ChargingTechViewModelTest :
    ShouldSpec({
        val lists = ChargingTechLists(
            plugStatus = listOf("Not connected", "Connected"),
            mainsCurrentType = listOf("Nok", "AC mono"),
            supervisorState = listOf("Init", "Wait"),
            completionStatus = listOf("Init", "Done"),
            evseStatus = listOf("S0", "S1"),
            limitReached = listOf("No", "Yes"),
        )
        val start = ChargingTechState(Car.ZOE_R90)
        val locale = Locale.getDefault()

        beforeTest {
            Dispatchers.setMain(UnconfinedTestDispatcher())
            Locale.setDefault(Locale.US)
        }
        afterTest {
            Dispatchers.resetMain()
            Locale.setDefault(locale)
        }

        context("the texts") {
            should("be as in the baseline when every field was updated with NaN") {
                val nan = Double.NaN
                val values = ChargingTechValues(
                    plugConnected = nan, acPilot = nan, availableChargingPower = nan, userSoc = nan, realSoc = nan,
                    maxCharge = nan, availableEnergy = nan, batteryCurrent = nan, batteryVoltage = nan,
                    stateOfHealth = nan, hvKilometers = nan, rangeEstimate = nan,
                    compartmentTemperatures = List(12) { nan }, balancingBytes = List(12) { nan },
                    mainsCurrentType = nan, phaseCurrents = List(3) { nan }, mainsActivePower = nan,
                    groundResistance = nan, supervisorState = nan, completionStatus = nan,
                )

                val state = ChargingTechViewModel.next(start, values, lists)

                state.plug shouldBe "Not connected"
                state.maxPilot shouldBe "NaN"
                state.availableChargingPower shouldBe ""
                state.userSoc shouldBe ""
                state.energyToFull shouldBe "-"
                state.dcPower shouldBe "NaN"
                state.current shouldBe ""
                state.stateOfHealth shouldBe "NaN"
                state.range shouldBe "NaN"
                state.compartmentTemperatures[0] shouldBe "NaN"
                state.balancing[11] shouldBe "00"
                state.mainsCurrentType shouldBe "Nok"
                state.phaseCurrents[2] shouldBe ""
                state.phaseVoltages shouldBe listOf("-", "-", "-")
                state.supervisorState shouldBe "Init"
                state.completionStatus shouldBe "Init"
            }

            should("be formatted as in the activity") {
                val values = ChargingTechValues(
                    plugConnected = 1.0, acPilot = 16.4, availableChargingPower = 11.04, userSoc = 80.0,
                    availableEnergy = 40.0, batteryVoltage = 400.0, batteryCurrent = -25.0, stateOfHealth = 95.6,
                    rangeEstimate = 250.4, compartmentTemperatures = List(12) { 15.0 }, balancingBytes = List(12) { 10.0 },
                    evse = EvseValues(status = 1.0, maxPower = 50.0, powerLimitReached = 1.0),
                )

                val state = ChargingTechViewModel.next(start, values, lists)

                state.plug shouldBe "Connected"
                state.maxPilot shouldBe "16"
                state.availableChargingPower shouldBe "11.0"
                state.userSoc shouldBe "80.0"
                state.availableEnergy shouldBe "40.0"
                // 40 kWh at 80 %: 10 kWh to full
                state.energyToFull shouldBe "10.0"
                state.dcPower shouldBe "-10.0"
                state.current shouldBe "-25.0"
                state.stateOfHealth shouldBe "96"
                state.range shouldBe "250"
                state.compartmentTemperatures[3] shouldBe " 15"
                state.balancing[3] shouldBe "0A"
                state.evse.status shouldBe "S1"
                state.evse.maxPower shouldBe "50.0"
                state.evse.powerLimitReached shouldBe "Yes"
            }

            should("handle the special values") {
                val values = ChargingTechValues(
                    availableChargingPower = 45.5,
                    rangeEstimate = 1023.0,
                    plugConnected = 7.0,
                    userSoc = 0.0,
                    availableEnergy = 3.0,
                )

                val state = ChargingTechViewModel.next(start, values, lists)

                state.availableChargingPower shouldBe "-"
                state.range shouldBe "---"
                // outside the list: the text stays
                state.plug shouldBe "-"
                // no usable state of charge: energy to full stays
                state.energyToFull shouldBe "-"
            }

            should("keep the text of a value not polled") {
                val first = ChargingTechViewModel.next(start, ChargingTechValues(realSoc = 50.0), lists)

                ChargingTechViewModel.next(first, ChargingTechValues(), lists).realSoc shouldBe "50.0"
            }
        }

        should("follow the use case") {
            runTest {
                val obd = FakeObdRepository().apply { emit(mapOf(Sid.RealSoC to 55.0)) }
                val useCase = ObserveChargingTechUseCase(obd, { Car.ZOE_PH2 }, { false }) { _, _ -> }

                val state = ChargingTechViewModel(useCase, Car.ZOE_PH2, lists).state.first { it.realSoc != "-" }

                state.realSoc shouldBe "55.0"
                state.showEvse shouldBe true
            }
        }
    })
