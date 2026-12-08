import canze.Android
import canze.configureCodeQuality
import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

/**
 * An Android app in Kotlin: AGP and the Kotlin plugin, the SDK levels of [Android], JDK 21 for Java
 * and Kotlin, BuildConfig, and the code quality checks (ktlint, detekt).
 */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            pluginManager.apply("org.jetbrains.kotlin.android")

            extensions.configure<ApplicationExtension> {
                compileSdk = Android.COMPILE_SDK
                compileSdkMinor = Android.COMPILE_SDK_MINOR
                defaultConfig.minSdk = Android.MIN_SDK
                defaultConfig.targetSdk = Android.TARGET_SDK
                buildFeatures.buildConfig = true
                // Java and Kotlin must target the same JVM version (Kotlin's JVM target validation)
                compileOptions.sourceCompatibility = JavaVersion.VERSION_21
                compileOptions.targetCompatibility = JavaVersion.VERSION_21
            }
            // JDK 21 compiles both Java and Kotlin, whatever JDK runs Gradle
            extensions.configure<KotlinAndroidProjectExtension> {
                jvmToolchain(Android.JAVA_VERSION)
            }

            configureCodeQuality()
        }
    }
}
