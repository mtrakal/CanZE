package lu.fisch.canze.domain.charging

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContainAnyOf
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.obd.FakeObdRepository

@OptIn(ExperimentalCoroutinesApi::class)
class ObserveChargingTechUseCaseTest :
    ShouldSpec({
        fun useCase(obd: FakeObdRepository, car: Car, altFields: Boolean = false, resolutions: MutableList<Pair<String, Double>> = mutableListOf()) =
            ObserveChargingTechUseCase(obd, { car }, { altFields }) { sid, resolution -> resolutions += sid to resolution }

        context("polling") {
            should("use the intervals of the activity") {
                val obd = FakeObdRepository().apply { emit(emptyMap()) }

                useCase(obd, Car.ZOE_R90)().first()

                // tester init once, battery 5 s, tester awake 1.5 s, charger at the frame rate
                obd.intervals shouldBe listOf(-2, 5_000, 1_500, 0)
                obd.observed[0] shouldBe listOf(Sid.BcbTesterInit)
                obd.observed[1] shouldHaveSize 12 + 24
                obd.observed[2] shouldBe listOf(Sid.BcbTesterAwake)
            }

            should("ask the charger fields the car has") {
                val phaseVoltages = ObserveChargingTechUseCase.PHASE_VOLTAGES
                val interPhase = ObserveChargingTechUseCase.INTER_PHASE_VOLTAGES
                val evse = ObserveChargingTechUseCase.EVSE_SIDS

                val zoe = ObserveChargingTechUseCase.chargerSids(Car.ZOE_R240)
                zoe shouldContainAll phaseVoltages + interPhase
                zoe shouldNotContainAnyOf evse

                val ph2 = ObserveChargingTechUseCase.chargerSids(Car.ZOE_PH2)
                ph2 shouldNotContainAnyOf phaseVoltages
                ph2 shouldContainAll interPhase + evse

                ObserveChargingTechUseCase.chargerSids(Car.SPRING) shouldNotContainAnyOf phaseVoltages + interPhase + evse
            }

            should("not read the BCB version without alt fields") {
                val obd = FakeObdRepository().apply { emit(emptyMap()) }

                useCase(obd, Car.ZOE_Q210)().first()

                obd.observed.flatten() shouldNotContainAnyOf listOf(Sid.BcbVersion)
            }
        }

        should("map the values") {
            val obd = FakeObdRepository().apply {
                emit(
                    mapOf(
                        Sid.PlugConnected to 1.0,
                        Sid.UserSoC to 80.0,
                        Sid.Preamble_CompartmentTemperatures + "296" to 21.0,
                        Sid.Preamble_BalancingBytes + "104" to 255.0,
                        Sid.Phase3CurrentRMS to 15.5,
                        Sid.InterPhaseVoltage31 to 400.0,
                    ),
                )
            }

            val values = useCase(obd, Car.ZOE_R90)().first()

            values.plugConnected shouldBe 1.0
            values.userSoc shouldBe 80.0
            values.compartmentTemperatures[11] shouldBe 21.0
            values.balancingBytes[11] shouldBe 255.0
            values.phaseCurrents[2] shouldBe 15.5
            values.interPhaseVoltages[2] shouldBe 400.0
            // not sent, not polled on this car
            values.realSoc.shouldBeNull()
            values.evse.status.shouldBeNull()
        }

        should("set the pilot resolution from BCB version updates in alt fields mode") {
            runTest {
                val obd = FakeObdRepository().apply { emit(mapOf(Sid.BcbVersion to 0x0700.toDouble())) }
                val resolutions = mutableListOf<Pair<String, Double>>()
                val job = launch(UnconfinedTestDispatcher(testScheduler)) {
                    useCase(obd, Car.ZOE_Q210, altFields = true, resolutions)().collect { }
                }

                // the current value at the start is no update
                resolutions shouldBe emptyList()
                obd.emit(mapOf(Sid.BcbVersion to 0x0700.toDouble()))
                obd.emit(mapOf(Sid.BcbVersion to 0x0900.toDouble()))
                job.cancel()

                resolutions shouldBe listOf(Sid.ACPilotDutyCycle to 1.0, Sid.ACPilotDutyCycle to 0.5)
            }
        }
    })
