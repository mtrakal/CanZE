import canze.libs
import canze.library
import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * JVM unit tests on the JUnit Platform: Kotest `ShouldSpec` + MockK for new tests, JUnit 4 tests
 * (Robolectric) on the vintage engine, coroutines-test.
 */
class AndroidUnitTestConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.withPlugin("com.android.application") {
                pluginManager.apply("de.mannodermaus.android-junit5")

                extensions.configure<ApplicationExtension> {
                    // android.* stubs (Log, ...) return defaults instead of throwing in JVM unit tests
                    testOptions.unitTests.isReturnDefaultValues = true
                    // Kotest / JUnit 5 specs and the JUnit 4 tests (vintage engine) on the JUnit Platform
                    testOptions.unitTests.all { it.useJUnitPlatform() }
                }

                listOf(
                    "kotest-runner-junit5",
                    "kotest-assertions-core",
                    "mockk",
                    "junit-jupiter",
                    "junit",
                    "kotlinx-coroutines-test",
                ).forEach { dependencies.add("testImplementation", libs.library(it)) }
                dependencies.add("testImplementation", dependencies.platform(libs.library("junit-bom")))
                dependencies.add("testRuntimeOnly", libs.library("junit-vintage-engine"))
                dependencies.add("testRuntimeOnly", libs.library("junit-platform-launcher"))
            }
        }
    }
}
