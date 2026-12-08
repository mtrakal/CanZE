package lu.fisch.canze.benchmarks

import androidx.benchmark.macro.junit4.BaselineProfileRule
import org.junit.Rule
import org.junit.Test

/**
 * Generates the baseline profile of a cold start to the home screen, also as the startup profile
 * (DEX layout): `./gradlew :app:generateBaselineProfile`. No car is connected, so it covers the app
 * start, not the live screens.
 */
class StartupBaselineProfile {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(TARGET_PACKAGE, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
    }
}
