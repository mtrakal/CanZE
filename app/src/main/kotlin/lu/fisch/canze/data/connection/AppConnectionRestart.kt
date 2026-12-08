package lu.fisch.canze.data.connection

import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.domain.connection.ConnectionRestart

/**
 * The default [ConnectionRestart] for devices created without one: the app's [ConnectionManager].
 * Like `AppLog`, until every device gets it passed in (the [lu.fisch.canze.data.device.DeviceFactory] does).
 */
object AppConnectionRestart : ConnectionRestart {
    override fun restart() = CanZeApplication.container.connectionManager.restart()
}
