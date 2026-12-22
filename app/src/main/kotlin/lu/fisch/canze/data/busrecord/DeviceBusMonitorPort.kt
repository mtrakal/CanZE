package lu.fisch.canze.data.busrecord

import lu.fisch.canze.data.connection.ConnectionManager
import lu.fisch.canze.devices.Device
import lu.fisch.canze.devices.ELM327
import lu.fisch.canze.domain.busrecord.BusMonitorPort
import lu.fisch.canze.domain.busrecord.BusRange

/** [BusMonitorPort] over the current [Device] (an ELM327) and the [ConnectionManager]. */
class DeviceBusMonitorPort(private val device: () -> Device?, private val connectionManager: ConnectionManager) : BusMonitorPort {
    override fun stopPoller() = connectionManager.stopPoller()

    override fun startPoller() = connectionManager.startPoller()

    override val canMonitor: Boolean
        get() = (device() as? ELM327)?.isConnected == true

    override fun monitor(ranges: List<BusRange>, dwellMs: Long, running: () -> Boolean, onFrame: (String) -> Unit): String? {
        val elm = device() as? ELM327 ?: return "no ELM327"
        return elm.monitorBus(ranges.map { it.filter to it.mask }, dwellMs, running, onFrame)
    }
}
