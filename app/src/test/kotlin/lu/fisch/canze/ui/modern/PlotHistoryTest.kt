package lu.fisch.canze.ui.modern

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest

class PlotHistoryTest :
    ShouldSpec({
        should("put the stored points in the window before the live ones, one per second, without NaN") {
            val stored = listOf(0L to 1.0, 50_000L to 2.0, 50_400L to 3.0, 70_000L to Double.NaN, 80_000L to 4.0, 95_000L to 5.0)
            val live = listOf(90_000L to 9.0)

            withStored(live, stored, now = 100_000L, windowMs = 60_000L) shouldBe listOf(50_000L to 3.0, 80_000L to 4.0, 90_000L to 9.0)
        }

        should("start the scan with the state read from storage") {
            runTest {
                val states = flowOf(1, 2).scanFrom(StandardTestDispatcher(testScheduler), { 10 }) { sum, value -> sum + value }.toList()

                states shouldBe listOf(10, 11, 13)
            }
        }
    })
