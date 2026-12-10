import canze.libs
import canze.library
import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension

/**
 * Jetpack Compose: the Compose compiler plugin, `buildFeatures.compose`, the Compose BOM for the app
 * and its tests, and the tooling for previews in debug builds.
 *
 * `-Pcanze.composeReports=true` writes the Compose compiler reports (stability of the classes and
 * the skippability of the composables) to `app/build/compose-reports`.
 */
class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.withPlugin("com.android.application") {
                pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
                extensions.configure<ApplicationExtension> { buildFeatures.compose = true }
                if (providers.gradleProperty("canze.composeReports").orNull.toBoolean()) {
                    extensions.configure<ComposeCompilerGradlePluginExtension> {
                        reportsDestination.set(layout.buildDirectory.dir("compose-reports"))
                        metricsDestination.set(layout.buildDirectory.dir("compose-reports"))
                    }
                }

                val bom = dependencies.platform(libs.library("compose-bom"))
                dependencies.add("implementation", bom)
                dependencies.add("testImplementation", bom)
                dependencies.add("implementation", libs.library("compose-ui-tooling-preview"))
                dependencies.add("debugImplementation", libs.library("compose-ui-tooling"))
            }
        }
    }
}
