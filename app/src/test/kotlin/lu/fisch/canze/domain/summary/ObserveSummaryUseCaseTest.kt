package lu.fisch.canze.domain.summary

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.doubles.shouldBeNaN
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.FieldCatalog

class ObserveSummaryUseCaseTest :
    ShouldSpec({
        /** A car that defines [sids]; every unit is "km". */
        fun catalog(sids: Set<String>): FieldCatalog = mockk {
            every { changes } returns flowOf(Unit)
            every { exists(any()) } answers { firstArg<String>() in sids }
            every { unit(any()) } returns "km"
        }

        val allFirst = SummaryItem.entries.flatMap { it.sids.take(1) }.toSet()

        should("choose the rows again when the definitions are loaded after the screen opened") {
            val loaded = mutableSetOf<String>()
            val reloads = MutableStateFlow(0)
            val catalog: FieldCatalog = mockk {
                every { changes } returns reloads.map { }
                every { exists(any()) } answers { firstArg<String>() in loaded }
                every { unit(any()) } returns "km"
            }
            val obd = FakeObdRepository().apply { emit(mapOf("42e.0" to 64.0)) }
            val rows = ObserveSummaryUseCase(obd, catalog)()

            rows.first() shouldBe emptyList()
            loaded += "42e.0"
            reloads.value = 1
            rows.first() shouldBe listOf(SummaryLine(SummaryItem.USER_SOC, "42e.0", "km", 64.0))
        }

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
