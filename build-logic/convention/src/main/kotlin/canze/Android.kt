package canze

import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

/** SDK levels and the JVM version of the CanZE build. */
object Android {
    const val COMPILE_SDK = 37

    /** compileSdk 37.1: Compose 1.13 requires it (AAR metadata). */
    const val COMPILE_SDK_MINOR = 1
    const val TARGET_SDK = 37
    const val MIN_SDK = 24
    const val JAVA_VERSION = 21
}

/** The `libs` version catalog (gradle/libs.versions.toml) of the project. */
internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.library(alias: String) = findLibrary(alias).get()
