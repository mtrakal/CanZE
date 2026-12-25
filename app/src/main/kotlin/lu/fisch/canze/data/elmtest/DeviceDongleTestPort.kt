package lu.fisch.canze.data.elmtest

import lu.fisch.canze.actors.Fields
import lu.fisch.canze.data.connection.ConnectionManager
import lu.fisch.canze.devices.Device
import lu.fisch.canze.devices.ELM327
import lu.fisch.canze.domain.elmtest.DongleSpeed
import lu.fisch.canze.domain.elmtest.DongleTestPort

/** [DongleTestPort] over the current [Device] and the [ConnectionManager]. */
class DeviceDongleTestPort(
    private val device: () -> Device?,
    private val connectionManager: ConnectionManager,
    private val reloadSettings: () -> Unit,
    private val spring: () -> Boolean,
    private val altFields: () -> Boolean,
    private val findField: (String) -> Any? = { Fields.instance.getBySID(it) },
) : DongleTestPort {

    override fun stopPoller() = connectionManager.stopPoller()

    override fun startPoller() = connectionManager.startPoller()

    override fun hasDevice(): Boolean = device() != null

    override fun reloadSettings() = reloadSettings.invoke()

    override val isConnected: Boolean
        get() = device()?.isConnected == true

    override val connectsItself: Boolean
        get() = device()?.usesBluetoothManager() == false

    override fun connect() {
        val current = device() ?: return
        current.connect()
        // connecting starts the poller, which must not talk to the dongle during the test
        current.stopAndJoin()
    }

    override fun initDevice(): Boolean = device()?.initDevice(1) == true

    override val lastInitProblem: String
        get() = device()?.lastInitProblem.orEmpty()

    override fun hasField(sid: String): Boolean = findField(sid) != null

    override val isSpring: Boolean
        get() = spring()

    override val altFieldsMode: Boolean
        get() = altFields()

    override val hasDiagnostics: Boolean
        get() = device() is ELM327

    override fun runDiagnostics(report: (String) -> Unit) {
        (device() as? ELM327)?.runDiagnostics { line -> report(line.orEmpty()) }
    }

    override fun measureSpeed(report: (String) -> Unit): DongleSpeed? = (device() as? ELM327)?.measureSpeed(report)
}
