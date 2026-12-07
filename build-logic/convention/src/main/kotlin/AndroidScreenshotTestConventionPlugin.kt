import canze.libs
import canze.library
import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Screenshot tests of Compose screens on the JVM (no device): Robolectric + Roborazzi.
 * `recordRoborazziDebug` writes `docs/screenshots/compose/`, `verifyRoborazziDebug` compares.
 */
class AndroidScreenshotTestConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.withPlugin("com.android.application") {
                pluginManager.apply("io.github.takahirom.roborazzi")

                // Robolectric needs the merged resources, assets and manifest
                extensions.configure<ApplicationExtension> {
                    testOptions.unitTests.isIncludeAndroidResources = true
                }

                listOf("robolectric", "roborazzi", "roborazzi-compose", "roborazzi-junit-rule", "compose-ui-test-junit4")
                    .forEach { dependencies.add("testImplementation", libs.library(it)) }
                dependencies.add("debugImplementation", libs.library("compose-ui-test-manifest"))
            }
        }
    }
}
