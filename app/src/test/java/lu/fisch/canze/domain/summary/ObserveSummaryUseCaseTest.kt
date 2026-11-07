package lu.fisch.canze.domain.summary

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.shouldBeNaN
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FieldCatalog

class ObserveSummaryUseCaseTest :
    ShouldSpec({
        /** A car that defines [sids]; every unit is "km". */
        fun catalog(sids: Set<String>): FieldCatalog = mockk {
            every { exists(any()) } answers { firstArg<String>() in sids }
            every { unit(any()) } returns "km"
        }

        val allFirst = SummaryItem.entries.flatMap { it.sids.take(1) }.toSet()

        context("the rows") {
            should("show every row with the first SID the car knows") {
                val lines = ObserveSummaryUseCase(FakeObdRepository(), catalog(allFirst)).lines()

                lines.map { it.item } shouldBe SummaryItem.entries
                lines.first { it.item == SummaryItem.ODOMETER }.sid shouldBe ObserveSummaryUseCase.REAL_ODOMETER
                lines.first { it.item == SummaryItem.TRIP_CONSUMPTION }.sid shouldBe null
                lines.first { it.item == SummaryItem.SPEED }.unit shouldBe "km"
            }

            should("fall back to the next SID and leave out unknown rows") {
                val sids = setOf("42e.0", ObserveSummaryUseCase.EVC_ODOMETER, ObserveSummaryUseCase.TRIP_METER_B)

                val lines = ObserveSummaryUseCase(FakeObdRepository(), catalog(sids)).lines()

                // no trip energy: no trip consumption either
                lines.map { it.item } shouldBe listOf(SummaryItem.USER_SOC, SummaryItem.TRIP_DISTANCE, SummaryItem.ODOMETER)
                lines.last().sid shouldBe ObserveSummaryUseCase.EVC_ODOMETER
            }
        }

        context("the values") {
            should("poll the shown fields every 5 s and map their values") {
                val obd = FakeObdRepository().apply { emit(mapOf("42e.0" to 64.5)) }
                val sids = setOf("42e.0", "5d7.0")

                val lines = ObserveSummaryUseCase(obd, catalog(sids))().first()

                lines[0].value shouldBe 64.5
                lines[1].value.shouldBeNaN()
                obd.observed shouldBe listOf(listOf("42e.0", "5d7.0"))
                obd.intervals shouldBe listOf(5_000)
            }
        }
    })
