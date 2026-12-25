package lu.fisch.canze.domain.elmtest

/** The configured dongle as the dongle self test sees it. */
interface DongleTestPort {
    /** Stops the poller (the connection stays). */
    fun stopPoller()

    /** Starts the poller again if the dongle is connected. */
    fun startPoller()

    /** A dongle is configured (a device exists). */
    fun hasDevice(): Boolean

    /** Asks the app to load the settings again, which creates the device; returns at once. */
    fun reloadSettings()

    val isConnected: Boolean

    /** USB, WiFi and BLE dongles connect themselves; classic Bluetooth goes through the Bluetooth manager. */
    val connectsItself: Boolean

    /** Connects a dongle that [connectsItself] and stops the poller the connection started. */
    fun connect()

    /** Initialises the dongle; false if that failed, see [lastInitProblem]. */
    fun initDevice(): Boolean

    val lastInitProblem: String

    fun hasField(sid: String): Boolean

    val isSpring: Boolean

    /** "Use ISO-TP fields" (alternative fields): free frames are not tested. */
    val altFieldsMode: Boolean

    /** The dongle is an ELM327, which can report its raw answers ([runDiagnostics]). */
    val hasDiagnostics: Boolean

    /** Sends a series of AT commands and requests and reports each raw answer (blocks for seconds). */
    fun runDiagnostics(report: (String) -> Unit)

    /** Measures the speed of the link: small requests, then the whole bus (blocks for about 12 s); null if not an ELM327. */
    fun measureSpeed(report: (String) -> Unit): DongleSpeed?
}
