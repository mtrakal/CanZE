package lu.fisch.canze.data.settings

import android.content.Context
import android.content.pm.PackageManager
import android.os.Environment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.classes.Crashlytics
import lu.fisch.canze.database.CanzeDataSource

/*
 * What the settings screen needs from the platform besides the settings themselves.
 */

/**
 * "Version:1.68 (debug-branch) Build:2026-11-06 14:57:36". Gradle reuses the configured TIMESTAMP
 * across local builds, so debug builds show the install time (it tells better which build runs).
 * Just "Version:" when that cannot be read.
 */
fun appVersionInfo(context: Context): String {
    val version = context.getString(R.string.version)
    return try {
        val buildTime = if (BuildConfig.DEBUG) {
            context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        } else {
            BuildConfig.TIMESTAMP
        }
        val format = SimpleDateFormat(context.getString(R.string.format_YMDHM), Locale.getDefault())
        version + BuildConfig.VERSION_NAME + " (" + BuildConfig.BUILD_TYPE + "-" + BuildConfig.BRANCH + ") " +
            context.getString(R.string.build) + format.format(Date(buildTime))
    } catch (e: PackageManager.NameNotFoundException) {
        Crashlytics.logException(e)
        version
    }
}

/** The shared storage the logs go to is mounted (its free space is not checked). */
fun storageAvailable(): Boolean = Environment.MEDIA_MOUNTED == Environment.getExternalStorageState()

/** The name of the SharedPreferences file of the old data cache. */
private const val DATA_FILE = "lu.fisch.canze.data"

/**
 * "Clear cached data" besides the settings: the old data file (`DATA_FILE`, a
 * SharedPreferences file the app no longer writes), the stored field values and the fields in memory.
 */
fun clearCachedData(context: Context) {
    context.deleteSharedPreferences(DATA_FILE)
    CanzeDataSource.instance?.clear()
    CanZeApplication.container.fields.clearAllFields()
}
