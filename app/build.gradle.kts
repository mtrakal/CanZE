// Shared setup is in the convention plugins (build-logic/README.md); only what is specific to the app
// is here.
plugins {
    id("canze.android.application")
    id("canze.android.compose")
    id("canze.android.unit-test")
    id("canze.android.screenshot-test")
    id("canze.android.release")
    id("canze.android.baseline-profile")
    id("canze.kover")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "lu.fisch.canze"

    defaultConfig {
        applicationId = "cz.mtrakal.canze"
        buildConfigField("long", "TIMESTAMP", "${System.currentTimeMillis()}L")
        buildConfigField("String", "BRANCH", "\"debug\"")
    }

    buildTypes {
        release {
            // R8: shrinking, optimisation and obfuscation of the code (full mode), optimised resource
            // shrinking; the mapping goes to Crashlytics and the GitHub release
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
        disable += "TypographyFractions"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)

    // Compose (the BOM and the preview tooling come from canze.android.compose)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material3.navigation.suite)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Views of the classic style
    implementation(libs.androidx.legacy.support.v4)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.preference)
    implementation(libs.toastcompat)

    // Firebase (active when app/google-services.json is present, canze.android.release)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)

    // USB dongles
    implementation(libs.usb.serial.for1.android)

    // Android Auto
    implementation(libs.androidx.app)
    implementation(libs.androidx.app.projected)
    testImplementation(libs.androidx.app.testing)

    // the baseline and startup profiles (canze.android.baseline-profile)
    baselineProfile(project(":benchmarks"))
}
