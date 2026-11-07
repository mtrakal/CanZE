package lu.fisch.canze.domain.auxbatt

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.shouldBeNaN
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import lu.fisch.canze.domain.obd.FakeObdRepository

class ObserveAuxBattUseCaseTest :
    ShouldSpec({
        should("map the fields to the values") {
            val obd = FakeObdRepository().apply {
                emit(
                    mapOf(
                        ObserveAuxBattUseCase.VOLTAGE to 12.6,
                        ObserveAuxBattUseCase.CURRENT to -3.0,
                        ObserveAuxBattUseCase.VEHICLE_STATE to 2.0,
                        ObserveAuxBattUseCase.CURRENT_UNDER_LOAD to 1.5,
                    ),
                )
            }

            val values = ObserveAuxBattUseCase(obd)().first()

            values.voltage shouldBe 12.6
            values.current shouldBe -3.0
            values.vehicleState shouldBe 2.0
            values.currentUnderLoad shouldBe 1.5
            values.auxStatus.shouldBeNaN()
        }

        should("poll at the intervals of AuxBattTechActivity") {
            val obd = FakeObdRepository().apply { emit(emptyMap()) }

            ObserveAuxBattUseCase(obd)().first()

            obd.observed shouldBe listOf(
                listOf("7ec.622005.24"),
                listOf("1fd.0", "7ec.623028.24", "638.37"),
                listOf("35c.5"),
                listOf("7ec.623485.24", "7ec.623484.24"),
            )
            obd.intervals shouldBe listOf(2_000, 1_000, 0, 6_000)
        }
    })
