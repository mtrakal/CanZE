import canze.libs
import canze.library
import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Jetpack Compose: the Compose compiler plugin, `buildFeatures.compose`, the Compose BOM for the app
 * and its tests, and the tooling for previews in debug builds.
 */
class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.withPlugin("com.android.application") {
                pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
                extensions.configure<ApplicationExtension> { buildFeatures.compose = true }

                val bom = dependencies.platform(libs.library("compose-bom"))
                dependencies.add("implementation", bom)
                dependencies.add("testImplementation", bom)
                dependencies.add("implementation", libs.library("compose-ui-tooling-preview"))
                dependencies.add("debugImplementation", libs.library("compose-ui-tooling"))
            }
        }
    }
}
