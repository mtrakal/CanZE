package lu.fisch.canze.domain.dump

/**
 * A text file in the app's export folder that a diagnostics screen writes its output to
 * (`createDump` / `log` / `closeDump` of the old screens).
 */
interface DumpWriter {
    /** Creates `<name>-<date>.txt` and opens it for appending; its path, or null if that is not possible. */
    fun open(name: String): String?

    /** Appends [text] and a line break; write errors are ignored. */
    fun write(text: String)

    /** Closes the file (if one is open). */
    fun close()
}
