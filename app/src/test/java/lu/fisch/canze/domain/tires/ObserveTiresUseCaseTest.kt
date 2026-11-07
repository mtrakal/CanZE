package lu.fisch.canze.domain.tires

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.tires.ObserveTiresUseCase.Companion.MISADAPTION
import lu.fisch.canze.domain.tires.ObserveTiresUseCase.Companion.PRESSURE_SIDS
import lu.fisch.canze.domain.tires.ObserveTiresUseCase.Companion.STATE_SIDS
import lu.fisch.canze.domain.tires.ObserveTiresUseCase.Companion.TPMS_STATE

class ObserveTiresUseCaseTest :
    ShouldSpec({
        should("poll the fields of TiresActivity at its intervals") {
            runTest {
                val obd = FakeObdRepository().apply { emit(emptyMap()) }

                ObserveTiresUseCase(obd)().first()

                obd.observed shouldBe listOf(
                    listOf(TPMS_STATE),
                    listOf(MISADAPTION, "673.11", "673.8", "673.5", "673.2", "673.40", "673.32", "673.24", "673.16"),
                )
                obd.intervals shouldBe listOf(1000, 6000)
            }
        }

        should("turn the values into codes") {
            runTest {
                val obd = FakeObdRepository().apply {
                    emit(
                        mapOf(
                            TPMS_STATE to 1.0,
                            MISADAPTION to 1.0,
                            STATE_SIDS.getValue(Wheel.FRONT_LEFT) to 4.0,
                            PRESSURE_SIDS.getValue(Wheel.REAR_RIGHT) to 2450.0,
                        ),
                    )
                }

                val status = ObserveTiresUseCase(obd)().drop(1).first()

                status.tpmsState shouldBe 1
                status.misadaption shouldBe 1
                status.states shouldBe mapOf(Wheel.FRONT_LEFT to 4)
                status.pressures shouldBe mapOf(Wheel.REAR_RIGHT to 2450)
            }
        }

        should("keep the last value when a field has none, ignore unknown codes") {
            val first = ObserveTiresUseCase.update(
                TiresStatus(),
                emptyMap(),
                mapOf(MISADAPTION to 0.0, STATE_SIDS.getValue(Wheel.FRONT_LEFT) to 2.0),
            )

            val second = ObserveTiresUseCase.update(
                first,
                mapOf(MISADAPTION to 0.0, STATE_SIDS.getValue(Wheel.FRONT_LEFT) to 2.0),
                mapOf(MISADAPTION to 5.0, STATE_SIDS.getValue(Wheel.FRONT_LEFT) to Double.NaN, STATE_SIDS.getValue(Wheel.REAR_LEFT) to 9.0),
            )

            second.misadaption shouldBe 0
            second.states shouldBe mapOf(Wheel.FRONT_LEFT to 2)
        }

        should("name the field that changed last") {
            val status = ObserveTiresUseCase.update(
                TiresStatus(lastUpdatedSid = "x"),
                mapOf(MISADAPTION to 0.0, TPMS_STATE to 1.0),
                mapOf(MISADAPTION to 1.0, TPMS_STATE to 1.0),
            )

            status.lastUpdatedSid shouldBe MISADAPTION
        }
    })
