package lu.fisch.canze.classes

import com.google.firebase.crashlytics.FirebaseCrashlytics

/**
 * Crash reporting through Firebase Crashlytics. Firebase is set up only when the build has
 * `app/google-services.json` (docs/RELEASE.md); without it both calls do nothing.
 */
object Crashlytics {
    fun logException(e: Exception) {
        instance()?.recordException(e)
    }

    fun logString(message: String) {
        instance()?.log(message)
    }

    // getInstance() throws IllegalStateException while no FirebaseApp is initialised
    private fun instance(): FirebaseCrashlytics? = runCatching { FirebaseCrashlytics.getInstance() }.getOrNull()
}
