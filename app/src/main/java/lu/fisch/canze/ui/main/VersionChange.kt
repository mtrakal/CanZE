package lu.fisch.canze.ui.main

import android.content.Context
import lu.fisch.canze.domain.settings.SettingsRepository

/** Notices that the app was updated since the last start (was `versionChangeCheck` of the old main activity). */
object VersionChange {
    /** The version name of the installed app; "" if it cannot be read. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    fun currentVersion(context: Context): String? = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    } catch (e: Exception) {
        // ignore this error, currentVersion = ""
        ""
    }

    /**
     * Compares [currentVersion] with the saved one. After an update the stored data are cleared
     * ([clearData]; there is no version specific migration) and the new version is saved.
     */
    fun check(repository: SettingsRepository, currentVersion: String?, clearData: () -> Unit) {
        if (currentVersion == repository.appVersion) return
        clearData()
        // if we successfully got the current version of the app, we save it in the preferences
        if (currentVersion != "") {
            // a null versionName removed the key before, which reads back as ""
            repository.appVersion = currentVersion.orEmpty()
        }
    }
}
