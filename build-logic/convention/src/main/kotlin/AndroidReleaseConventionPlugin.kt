import canze.AppVersion
import com.android.build.api.dsl.ApplicationExtension
import com.github.triplet.gradle.androidpublisher.ReleaseStatus
import com.github.triplet.gradle.play.PlayPublisherExtension
import com.google.firebase.appdistribution.gradle.AppDistributionExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.kotlin.dsl.configure
import java.util.Properties

/**
 * Everything a release needs, see docs/RELEASE.md:
 * - the version name and code from [AppVersion] and the build number (`-Pcanze.buildNumber`, else
 *   `GITHUB_RUN_NUMBER`, else 0); `./gradlew -q :app:printVersionName` prints the name;
 * - release signing with the upload key `release.keystore` (alias `canze_upload_key`), passwords from
 *   `keystore.properties` or the `CANZE_*` environment variables; without them the release is unsigned;
 * - the Google Play upload (Gradle Play Publisher): internal track, rolled out (completed);
 * - Firebase (Crashlytics, Analytics) when `google-services.json` is present in the module, only in
 *   release builds: debug builds do not start Firebase (`src/debug/AndroidManifest.xml` removes its
 *   init provider) and do not collect crash reports;
 * - Firebase App Distribution of the release App Bundle to testers (`appDistributionUploadRelease`).
 */
class AndroidReleaseConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.withPlugin("com.android.application") {
                configureVersion()
                configureSigning()
                configurePlay()
                configureFirebase()
            }
        }
    }

    private fun Project.configureVersion() {
        val buildNumber = providers.gradleProperty("canze.buildNumber")
            .orElse(providers.environmentVariable("GITHUB_RUN_NUMBER"))
            .map { requireNotNull(it.toIntOrNull()) { "The build number must be a number: $it" } }
            .getOrElse(0)
        extensions.configure<ApplicationExtension> {
            defaultConfig.versionName = AppVersion.NAME
            defaultConfig.versionCode = AppVersion.code(buildNumber)
        }
        // the release workflow checks that the GitHub tag matches the version
        tasks.register("printVersionName") {
            group = "help"
            description = "Prints the app version name (build-logic: canze.AppVersion)."
            val name = AppVersion.NAME
            doLast { println(name) }
        }
    }

    private fun Project.configureSigning() {
        val local = Properties()
        val localFile = rootProject.file("keystore.properties")
        if (localFile.exists()) localFile.inputStream().use(local::load)
        fun value(key: String, env: String): String? = providers.environmentVariable(env).orNull ?: local.getProperty(key)

        val storeFile = rootProject.file(value("storeFile", "CANZE_KEYSTORE_FILE") ?: "release.keystore")
        val storePassword = value("storePassword", "CANZE_KEYSTORE_PASSWORD")
        if (!storeFile.exists() || storePassword.isNullOrEmpty()) return

        extensions.configure<ApplicationExtension> {
            val release = signingConfigs.create("release") {
                this.storeFile = storeFile
                this.storePassword = storePassword
                keyAlias = value("keyAlias", "CANZE_KEY_ALIAS") ?: local.getProperty("keyAlias") ?: "canze_upload_key"
                keyPassword = value("keyPassword", "CANZE_KEY_PASSWORD") ?: storePassword
            }
            buildTypes.getByName("release").signingConfig = release
        }
    }

    private fun Project.configureFirebase() {
        // read by firebase_crashlytics_collection_enabled in the app manifest
        extensions.configure<ApplicationExtension> {
            buildTypes.getByName("debug").manifestPlaceholders["crashlyticsCollectionEnabled"] = "false"
            buildTypes.getByName("release").manifestPlaceholders["crashlyticsCollectionEnabled"] = "true"
        }
        if (file("google-services.json").exists()) {
            pluginManager.apply("com.google.gms.google-services")
            pluginManager.apply("com.google.firebase.crashlytics")
            // debug builds have the id suffix ".debug", which google-services.json does not list; they
            // do not start Firebase anyway
            tasks.matching { it.name.startsWith("process") && it.name.endsWith("DebugGoogleServices") }
                .configureEach { enabled = false }
            configureAppDistribution()
        }
    }

    /**
     * The release App Bundle to the tester groups (`-Pcanze.testerGroups`, default `testers`). An AAB
     * goes through the linked Google Play app; the service account needs the role "Firebase App
     * Distribution Admin" (the Firebase Admin SDK account of the project has it, so without
     * `firebase-service-account.json` the Play one is used). Release notes: `-Pcanze.releaseNotesFile`, else none.
     */
    private fun Project.configureAppDistribution() {
        pluginManager.apply("com.google.firebase.appdistribution")
        val credentials = providers.environmentVariable("CANZE_FIREBASE_CREDENTIALS").orNull
            ?: "firebase-service-account.json".takeIf { rootProject.file(it).exists() }
            ?: "play-service-account.json"
        val groups = providers.gradleProperty("canze.testerGroups").getOrElse("testers")
        val releaseNotes = providers.gradleProperty("canze.releaseNotesFile").orNull
        // AAB needs the app released in Google Play (a draft is not enough); APK goes to testers directly
        val artifact = providers.gradleProperty("canze.distributionArtifact").getOrElse("AAB")
        extensions.configure<ApplicationExtension> {
            (buildTypes.getByName("release") as ExtensionAware).extensions.configure<AppDistributionExtension> {
                artifactType = artifact
                serviceCredentialsFile = rootProject.file(credentials).path
                this.groups = groups
                releaseNotesFile = releaseNotes?.let { rootProject.file(it).path }
            }
        }
    }

    private fun Project.configurePlay() {
        pluginManager.apply("com.github.triplet.play")
        extensions.configure<PlayPublisherExtension> {
            val credentials = providers.environmentVariable("CANZE_PLAY_CREDENTIALS").getOrElse("play-service-account.json")
            serviceAccountCredentials.set(rootProject.file(credentials))
            defaultToAppBundles.set(true)
            track.set("internal")
            releaseStatus.set(ReleaseStatus.COMPLETED)
        }
    }
}
