package lu.fisch.canze.domain.logging

/**
 * Static entry point for code that cannot get a [Logger] injected yet (statics, activities).
 * Delegates to the logger set by [init]; logs nothing before that.
 *
 * Temporary: once the app has an `AppContainer`, loggers are passed in and this goes away.
 */
object AppLog : Logger {
    @Volatile
    private var logger: Logger = NoOpLogger

    @JvmStatic
    fun init(logger: Logger) {
        this.logger = logger
    }

    override fun v(message: String?, throwable: Throwable?) = logger.v(message, throwable)

    override fun d(message: String?, throwable: Throwable?) = logger.d(message, throwable)

    override fun i(message: String?, throwable: Throwable?) = logger.i(message, throwable)

    override fun w(message: String?, throwable: Throwable?) = logger.w(message, throwable)

    override fun e(message: String?, throwable: Throwable?) = logger.e(message, throwable)
}
