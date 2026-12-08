import androidx.baselineprofile.gradle.consumer.BaselineProfileConsumerExtension
import canze.libs
import canze.library
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * The app side of the baseline and startup profiles: the `:benchmarks` module (canze.android.benchmark)
 * generates them with `./gradlew :app:generateBaselineProfile` into
 * `src/main/generated/baselineProfiles` (committed), the release build compiles them in and lays out
 * the startup classes first in the DEX (startup profile), and profileinstaller installs the profile
 * where Google Play does not.
 */
class AndroidBaselineProfileConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("androidx.baselineprofile")
            extensions.configure<BaselineProfileConsumerExtension> {
                // generated on demand (it needs a device), not on every release build
                automaticGenerationDuringBuild = false
                saveInSrc = true
                mergeIntoMain = true
                // the startup profile orders the DEX: startup code in classes.dex
                dexLayoutOptimization = true
            }
            dependencies.add("implementation", libs.library("androidx-profileinstaller"))
            // the plugin adds the build types benchmarkRelease and nonMinifiedRelease (copies of release)
            // whose source sets ktlint cannot read; the release source set is checked anyway
            tasks.matching { task -> PROFILE_BUILD_TYPES.any { task.name.contains(it) && task.name.startsWith("runKtlint") } }
                .configureEach { enabled = false }
        }
    }

    private companion object {
        val PROFILE_BUILD_TYPES = listOf("BenchmarkRelease", "NonMinifiedRelease")
    }
}
