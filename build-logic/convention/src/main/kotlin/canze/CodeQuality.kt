package canze

import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jlleitschuh.gradle.ktlint.KtlintExtension

/**
 * ktlint and detekt, both with the Compose rules. Configs are in the default locations: the root
 * `.editorconfig` and `config/detekt/detekt.yml`. Existing findings stay in the module baselines
 * (`config/ktlint/baseline.xml`, `detekt-baseline-<variant>.xml`); new code must be clean.
 */
internal fun Project.configureCodeQuality() {
    pluginManager.apply("org.jlleitschuh.gradle.ktlint")
    extensions.configure<KtlintExtension> {
        version.set(libs.findVersion("ktlint").get().requiredVersion)
        android.set(true)
        verbose.set(true)
        filter {
            exclude("**/generated/**")
        }
    }

    pluginManager.apply("dev.detekt")
    extensions.configure<DetektExtension> {
        buildUponDefaultConfig.set(true)
        parallel.set(true)
    }

    dependencies.add("detektPlugins", libs.library("compose-rules-detekt"))
    dependencies.add("ktlintRuleset", libs.library("compose-rules-ktlint"))
}
