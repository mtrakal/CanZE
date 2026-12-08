import androidx.baselineprofile.gradle.producer.BaselineProfileProducerExtension
import canze.Android
import canze.configureCodeQuality
import canze.libs
import canze.library
import com.android.build.api.dsl.ManagedVirtualDevice
import com.android.build.api.dsl.TestExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.create
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

/**
 * A Macrobenchmark module for `:app`: generates its baseline and startup profiles
 * (`./gradlew :app:generateBaselineProfile`) and measures its startup
 * (`./gradlew :benchmarks:connectedBenchmarkReleaseAndroidTest`). Profiles are generated on the Gradle
 * managed device [MANAGED_DEVICE] (an AOSP image without Google services, downloaded on the first
 * run); `-Pcanze.profileOnDevice` uses the connected phone instead (rooted, or Android 13+).
 */
class AndroidBenchmarkConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.test")
            pluginManager.apply("org.jetbrains.kotlin.android")
            pluginManager.apply("androidx.baselineprofile")

            extensions.configure<TestExtension> {
                compileSdk = Android.COMPILE_SDK
                compileSdkMinor = Android.COMPILE_SDK_MINOR
                // Macrobenchmark and the baseline profile rule need Android 9 (API 28)
                defaultConfig.minSdk = BENCHMARK_MIN_SDK
                defaultConfig.targetSdk = Android.TARGET_SDK
                defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                compileOptions.sourceCompatibility = JavaVersion.VERSION_21
                compileOptions.targetCompatibility = JavaVersion.VERSION_21
                targetProjectPath = ":app"
                experimentalProperties["android.experimental.self-instrumenting"] = true
                testOptions.managedDevices.allDevices.create<ManagedVirtualDevice>(MANAGED_DEVICE) {
                    device = "Pixel 6"
                    apiLevel = MANAGED_DEVICE_API
                    systemImageSource = "aosp"
                }
            }
            extensions.configure<KotlinAndroidProjectExtension> {
                jvmToolchain(Android.JAVA_VERSION)
            }
            extensions.configure<BaselineProfileProducerExtension> {
                val onDevice = providers.gradleProperty("canze.profileOnDevice").isPresent
                useConnectedDevices = onDevice
                if (!onDevice) managedDevices += MANAGED_DEVICE
            }

            dependencies.add("implementation", libs.library("androidx-benchmark-macro-junit4"))
            dependencies.add("implementation", libs.library("androidx-test-runner"))

            configureCodeQuality()
        }
    }

    private companion object {
        const val MANAGED_DEVICE = "pixel6Api34"
        const val MANAGED_DEVICE_API = 34
        const val BENCHMARK_MIN_SDK = 28
    }
}
