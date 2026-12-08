package lu.fisch.canze.domain.logging

/** Logs nothing: the default before [AppLog.init] and for tests that do not care about logs. */
object NoOpLogger : Logger {
    override fun v(message: String?, throwable: Throwable?) {
        // no-op
    }

    override fun d(message: String?, throwable: Throwable?) {
        // no-op
    }

    override fun i(message: String?, throwable: Throwable?) {
        // no-op
    }

    override fun w(message: String?, throwable: Throwable?) {
        // no-op
    }

    override fun e(message: String?, throwable: Throwable?) {
        // no-op
    }
}
