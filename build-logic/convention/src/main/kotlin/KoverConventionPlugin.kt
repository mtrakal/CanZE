import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** Code coverage with Kover: `./gradlew :app:koverHtmlReportDebug`. */
class KoverConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlinx.kover")
            extensions.configure<KoverProjectExtension> {
                reports {
                    filters {
                        excludes {
                            classes("*.BuildConfig", "*.R", "*.R$*", "*$\$serializer")
                            // composables are covered by the screenshot tests
                            annotatedBy("androidx.compose.runtime.Composable")
                        }
                    }
                }
            }
        }
    }
}
