import org.gradle.plugin.use.PluginDependency

plugins {
    `kotlin-dsl`
}

group = "lu.fisch.canze.buildlogic"

kotlin {
    jvmToolchain(21)
}

// The plugins are only compiled against; the root build puts them on the classpath (`apply false`).
dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
    compileOnly(libs.plugins.detekt.toPluginMarker())
    compileOnly(libs.plugins.ktlint.toPluginMarker())
    compileOnly(libs.plugins.kover.toPluginMarker())
    compileOnly(libs.plugins.play.publisher.toPluginMarker())
    compileOnly(libs.play.publisher.api)
    compileOnly(libs.plugins.firebase.appdistribution.toPluginMarker())
    compileOnly(libs.baselineprofile.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "canze.android.application"
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("androidCompose") {
            id = "canze.android.compose"
            implementationClass = "AndroidComposeConventionPlugin"
        }
        register("androidUnitTest") {
            id = "canze.android.unit-test"
            implementationClass = "AndroidUnitTestConventionPlugin"
        }
        register("androidScreenshotTest") {
            id = "canze.android.screenshot-test"
            implementationClass = "AndroidScreenshotTestConventionPlugin"
        }
        register("androidRelease") {
            id = "canze.android.release"
            implementationClass = "AndroidReleaseConventionPlugin"
        }
        register("androidBaselineProfile") {
            id = "canze.android.baseline-profile"
            implementationClass = "AndroidBaselineProfileConventionPlugin"
        }
        register("androidBenchmark") {
            id = "canze.android.benchmark"
            implementationClass = "AndroidBenchmarkConventionPlugin"
        }
        register("kover") {
            id = "canze.kover"
            implementationClass = "KoverConventionPlugin"
        }
    }
}

/** Maps a catalog plugin alias to its marker artifact, so build-logic can compile against the plugin's API. */
fun Provider<PluginDependency>.toPluginMarker(): Provider<String> =
    map { "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version}" }
