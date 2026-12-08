import androidx.baselineprofile.gradle.consumer.BaselineProfileConsumerExtension
import canze.libs
import canze.library
import org.gradle.api.Plugin
import org.gradle.api.Project
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.kotlin.dsl.configure
import com.android.build.gradle.api.AndroidSourceDirectorySet as LegacySourceDirectorySet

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
            fixCopiedKotlinSources()
        }
    }

    /**
     * The plugin adds the build types benchmarkRelease and nonMinifiedRelease (copies of release) and
     * copies the Kotlin source folders of `release` into them, turning the lazy folder AGP 9 has there
     * into the path `provider(?)`: their compilation and ktlint fail on it. Puts the real folder in its
     * place (this finalizeDsl runs after the plugin's own).
     */
    private fun Project.fixCopiedKotlinSources() {
        extensions.configure<ApplicationAndroidComponentsExtension> {
            finalizeDsl { android ->
                PROFILE_BUILD_TYPES.forEach { buildType ->
                    val sourceSet = android.sourceSets.findByName(buildType.replaceFirstChar(Char::lowercase)) ?: return@forEach
                    val kotlin = sourceSet.kotlin as LegacySourceDirectorySet
                    val dirs = kotlin.srcDirs.filterNot { it.name.startsWith("provider(") }
                    kotlin.setSrcDirs(dirs + file("src/release/kotlin"))
                }
            }
        }
    }

    private companion object {
        val PROFILE_BUILD_TYPES = listOf("BenchmarkRelease", "NonMinifiedRelease")
    }
}
