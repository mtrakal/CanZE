import canze.AppVersion
import com.android.build.api.dsl.ApplicationExtension
import com.github.triplet.gradle.androidpublisher.ReleaseStatus
import com.github.triplet.gradle.play.PlayPublisherExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import java.util.Properties

/**
 * Everything a release needs, see docs/RELEASE.md:
 * - the version name and code ([AppVersion]) from `-Pcanze.versionName` and the build number
 *   (`-Pcanze.buildNumber`, else `GITHUB_RUN_NUMBER`);
 * - release signing with the upload key `release.keystore` (alias `canze_upload_key`), passwords from
 *   `keystore.properties` or the `CANZE_*` environment variables; without them the release is unsigned;
 * - the Google Play upload (Gradle Play Publisher): internal track, draft;
 * - Firebase (Crashlytics, Analytics) when `google-services.json` is present in the module.
 */
class AndroidReleaseConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.withPlugin("com.android.application") {
                configureVersion()
                configureSigning()
                configurePlay()
                if (file("google-services.json").exists()) {
                    pluginManager.apply("com.google.gms.google-services")
                    pluginManager.apply("com.google.firebase.crashlytics")
                }
            }
        }
    }

    private fun Project.configureVersion() {
        val version = AppVersion.of(
            versionName = providers.gradleProperty("canze.versionName").orNull,
            buildNumber = providers.gradleProperty("canze.buildNumber")
                .orElse(providers.environmentVariable("GITHUB_RUN_NUMBER")).orNull,
        )
        extensions.configure<ApplicationExtension> {
            defaultConfig.versionName = version.name
            defaultConfig.versionCode = version.code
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
                keyAlias = value("keyAlias", "CANZE_KEY_ALIAS") ?: local.getProperty("alias") ?: "canze_upload_key"
                keyPassword = value("keyPassword", "CANZE_KEY_PASSWORD") ?: storePassword
            }
            buildTypes.getByName("release").signingConfig = release
        }
    }

    private fun Project.configurePlay() {
        pluginManager.apply("com.github.triplet.play")
        extensions.configure<PlayPublisherExtension> {
            val credentials = providers.environmentVariable("CANZE_PLAY_CREDENTIALS").getOrElse("play-service-account.json")
            serviceAccountCredentials.set(rootProject.file(credentials))
            defaultToAppBundles.set(true)
            track.set("internal")
            releaseStatus.set(ReleaseStatus.DRAFT)
        }
    }
}
