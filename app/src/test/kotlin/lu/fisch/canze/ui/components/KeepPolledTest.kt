package lu.fisch.canze.ui.components

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import lu.fisch.canze.classes.Intervals
import lu.fisch.canze.domain.obd.FakeObdRepository
import lu.fisch.canze.domain.obd.ObdRepository
import lu.fisch.canze.widgets.Timeplot

@OptIn(ExperimentalCoroutinesApi::class)
class KeepPolledTest :
    ShouldSpec({
        should("poll the widget fields at their intervals, the others at the frame rate") {
            runTest {
                val obd = FakeObdRepository()
                val plot = Timeplot().apply {
                    addField("654.42")
                    addField("427.49")
                    addField("5d7.0")
                    intervals = Intervals("{'654.42':10000,'427.49':10000}".replace("'", "\""))
                }

                val polling = launch { keepPolled(plot) { obd } }
                advanceUntilIdle()
                polling.cancel()

                obd.observed.shouldContainExactlyInAnyOrder(listOf("654.42", "427.49"), listOf("5d7.0"))
                obd.intervals.shouldContainExactlyInAnyOrder(10_000, 0)
            }
        }

        should("not touch the repository without fields (screenshots)") {
            runTest {
                var asked = false
                keepPolled(Timeplot()) {
                    asked = true
                    FakeObdRepository() as ObdRepository
                }

                asked shouldBe false
            }
        }
    })
