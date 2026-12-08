package lu.fisch.canze.domain.driving.eco

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Sample interval of the held plateaus: the poller is irregular, the tests are not. */
private const val STEP_MS = 100L

/** Feeds [kw] every [STEP_MS] from [fromMs] to [toMs] (both included); returns the last sample. */
private fun EcoTracker.hold(kw: Double, fromMs: Long, toMs: Long): EcoSample {
    var sample = EcoSample(EcoState.NEUTRAL, null)
    for (now in fromMs..toMs step STEP_MS) {
        sample = update(kw, now)
    }
    return sample
}

class EcoTrackerTest :
    ShouldSpec({
        should("seed the mean with the first sample and classify it with the plain thresholds") {
            EcoTracker().update(30.0, 0) shouldBe EcoSample(EcoState.NORMAL, 30.0)
            EcoTracker().update(14.9, 0) shouldBe EcoSample(EcoState.ECO, 14.9)
            EcoTracker().update(15.0, 0) shouldBe EcoSample(EcoState.NORMAL, 15.0)
            EcoTracker().update(-1.0, 0) shouldBe EcoSample(EcoState.ECO, -1.0)
            EcoTracker().update(-2.0, 0) shouldBe EcoSample(EcoState.REGEN, -2.0)
            EcoTracker().update(50.0, 0) shouldBe EcoSample(EcoState.HIGH, 50.0)
        }

        should("settle in ECO for a constant 12 kW") {
            val tracker = EcoTracker()
            tracker.update(0.0, 0)

            tracker.hold(12.0, STEP_MS, 20_000L).state shouldBe EcoState.ECO
        }

        should("smooth a step from 12 to 60 kW: ECO first, NORMAL, then HIGH only after the mean passes 42") {
            val tracker = EcoTracker()
            tracker.update(12.0, 0)

            val states = (STEP_MS..8_000L step STEP_MS).associateWith { tracker.update(60.0, it).state }

            states[200L] shouldBe EcoState.ECO
            states[1_000L] shouldBe EcoState.NORMAL
            states[3_000L] shouldBe EcoState.NORMAL
            states[4_000L] shouldBe EcoState.HIGH
            states[8_000L] shouldBe EcoState.HIGH
        }

        should("move over two bands in one update when the sample gap is long") {
            val tracker = EcoTracker()
            tracker.update(12.0, 0)

            tracker.update(60.0, 4_000L) shouldBe EcoSample(EcoState.HIGH, 12.0 + (1 - exp(-1.0)) * 48.0)
        }

        should("not change state for jitter between 14 and 16 kW once settled") {
            val tracker = EcoTracker()
            var last: EcoState? = null
            var transitions = 0
            for (now in 0L..60_000L step STEP_MS) {
                val state = tracker.update(if ((now / STEP_MS) % 2 == 0L) 14.0 else 16.0, now).state
                if (last != null && state != last) transitions++
                last = state
            }

            transitions shouldBe 0
        }

        should("keep the hysteresis around the eco limit: up at 17 kW, down at 13 kW") {
            val tracker = EcoTracker()
            tracker.update(12.0, 0)

            tracker.hold(16.9, STEP_MS, 60_000L).state shouldBe EcoState.ECO
            tracker.hold(17.1, 60_000L + STEP_MS, 120_000L).state shouldBe EcoState.NORMAL
            tracker.hold(14.1, 120_000L + STEP_MS, 180_000L).state shouldBe EcoState.NORMAL
            tracker.hold(12.9, 180_000L + STEP_MS, 240_000L).state shouldBe EcoState.ECO
        }

        should("enter REGEN below -1 kW and leave it above +1 kW") {
            val tracker = EcoTracker()
            tracker.update(12.0, 0)

            tracker.hold(-0.5, STEP_MS, 60_000L).state shouldBe EcoState.ECO
            tracker.hold(-1.5, 60_000L + STEP_MS, 120_000L).state shouldBe EcoState.REGEN
            tracker.hold(0.5, 120_000L + STEP_MS, 180_000L).state shouldBe EcoState.REGEN
            tracker.hold(1.5, 180_000L + STEP_MS, 240_000L).state shouldBe EcoState.ECO
        }

        should("start NEUTRAL and stay NEUTRAL while no valid sample has come") {
            val tracker = EcoTracker()

            tracker.tick(0L) shouldBe EcoSample(EcoState.NEUTRAL, null)
            tracker.update(null, 100) shouldBe EcoSample(EcoState.NEUTRAL, null)
            tracker.update(Double.NaN, 200) shouldBe EcoSample(EcoState.NEUTRAL, null)
            tracker.update(Double.POSITIVE_INFINITY, 300) shouldBe EcoSample(EcoState.NEUTRAL, null)
        }

        should("ignore a single invalid sample in steady driving: the state and the mean stay") {
            val tracker = EcoTracker()
            tracker.hold(30.0, 0L, 10_000L)
            val before = tracker.tick(10_000L)

            tracker.update(Double.NaN, 10_100L) shouldBe before
            tracker.update(30.0, 10_200L).state shouldBe EcoState.NORMAL
        }

        should("keep NORMAL while every second sample is invalid") {
            val tracker = EcoTracker()
            tracker.update(30.0, 0L)

            val states = (100L..20_000L step STEP_MS).map { now ->
                tracker.update(if (now % 1_000L == 0L) Double.NaN else 30.0, now).state
            }

            states.all { it == EcoState.NORMAL } shouldBe true
            tracker.update(Double.NEGATIVE_INFINITY, 20_100L).state shouldBe EcoState.NORMAL
        }

        should("go NEUTRAL once no valid sample has come for more than 5 s, then re-seed from the next valid one") {
            val tracker = EcoTracker()
            tracker.update(30.0, 0L)

            val samples = (100L..6_000L step STEP_MS).associateWith { tracker.update(Double.NaN, it) }

            samples.getValue(5_000L) shouldBe EcoSample(EcoState.NORMAL, 30.0)
            samples.getValue(5_100L) shouldBe EcoSample(EcoState.NEUTRAL, null)
            samples.getValue(6_000L) shouldBe EcoSample(EcoState.NEUTRAL, null)
            tracker.update(50.0, 6_100L) shouldBe EcoSample(EcoState.HIGH, 50.0)
        }

        should("not flicker on a slow swing of 8 kW around the eco limit: no two changes within 3 s") {
            val tracker = EcoTracker()
            val changes = mutableListOf<Long>()
            var last: EcoState? = null
            var lowest = Double.MAX_VALUE
            var highest = -Double.MAX_VALUE
            for (now in 0L..60_000L step STEP_MS) {
                val sample = tracker.update(15.0 + 8.0 * sin(2 * PI * now / 6_000.0), now)
                sample.smoothedKw?.let {
                    lowest = minOf(lowest, it)
                    highest = maxOf(highest, it)
                }
                if (last != null && sample.state != last) changes += now
                last = sample.state
            }

            changes.zipWithNext { earlier, later -> later - earlier }.all { it >= 3_000L } shouldBe true
            (highest - lowest > 1.0) shouldBe true // the mean does move, so the test is not vacuous
        }

        should("store the thresholds coerced") {
            val tracker = EcoTracker()

            tracker.thresholds = EcoThresholds(2, 100)

            tracker.thresholds shouldBe EcoThresholds(5, 80)
        }

        should("go NEUTRAL after more than 5 s without a sample, and not before") {
            val tracker = EcoTracker()
            tracker.update(30.0, 0)

            tracker.tick(4_000L) shouldBe EcoSample(EcoState.NORMAL, 30.0)
            tracker.tick(5_001L) shouldBe EcoSample(EcoState.NEUTRAL, null)
        }

        should("use changed thresholds on the next update without a reset") {
            val tracker = EcoTracker()
            tracker.update(30.0, 0)
            tracker.thresholds = EcoThresholds(10, 30)

            tracker.hold(33.0, STEP_MS, 20_000L).state shouldBe EcoState.HIGH
        }

        should("go NEUTRAL on reset") {
            val tracker = EcoTracker()
            tracker.update(30.0, 0)

            tracker.reset()

            tracker.tick(100L) shouldBe EcoSample(EcoState.NEUTRAL, null)
        }
    })
