package lu.fisch.canze.domain.logging

/** Test logger: remembers every call as "level: message". Thread safe (the poller logs too). */
class RecordingLogger : Logger {
    private val entries = mutableListOf<String>()

    val lines: List<String>
        get() = synchronized(entries) { entries.toList() }

    fun contains(level: Char, messagePart: String): Boolean =
        lines.any { it.startsWith("$level: ") && it.contains(messagePart) }

    private fun add(level: Char, message: String?) {
        synchronized(entries) { entries.add("$level: $message") }
    }

    override fun v(message: String?, throwable: Throwable?) = add('V', message)

    override fun d(message: String?, throwable: Throwable?) = add('D', message)

    override fun i(message: String?, throwable: Throwable?) = add('I', message)

    override fun w(message: String?, throwable: Throwable?) = add('W', message)

    override fun e(message: String?, throwable: Throwable?) = add('E', message)
}
