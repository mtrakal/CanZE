package lu.fisch.canze.domain.logging

/**
 * Logging as the domain sees it. Pure Kotlin: the domain must not import `android.*` or the data
 * layer, so the Android implementation lives in `lu.fisch.canze.data.logging`.
 *
 * Classes created in code get a [Logger] in their constructor; places that cannot be injected yet
 * use [AppLog] until the app has an `AppContainer`.
 */
interface Logger {
    fun v(message: String?, throwable: Throwable? = null)

    fun d(message: String?, throwable: Throwable? = null)

    fun i(message: String?, throwable: Throwable? = null)

    fun w(message: String?, throwable: Throwable? = null)

    fun e(message: String?, throwable: Throwable? = null)
}
