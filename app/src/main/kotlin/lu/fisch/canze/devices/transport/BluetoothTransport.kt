/*
    CanZE
    Take a closer look at your ZE car

    Copyright (C) 2015 - The CanZE Team
    http://canze.fisch.lu

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or any
    later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/
package lu.fisch.canze.devices.transport

import java.io.IOException
import lu.fisch.canze.bluetooth.BluetoothManager
import lu.fisch.canze.domain.elmtest.LinkIdentity

/**
 * Classic Bluetooth (SPP) transport. The connection itself is still managed by the
 * BluetoothManager singleton (connect / retry logic lives there).
 */
class BluetoothTransport(private val bluetooth: BluetoothManager, private val address: String? = null) : ElmTransport {
    override fun connect(): Boolean = isConnected

    override fun disconnect() {
        bluetooth.disconnect()
    }

    override val isConnected: Boolean
        get() = bluetooth.isConnected

    @Throws(IOException::class)
    override fun available(): Int = bluetooth.available()

    @Throws(IOException::class)
    override fun read(): Int = bluetooth.read()

    override fun write(message: String) {
        bluetooth.write(message)
    }

    override val name: String
        get() = "BT"

    /** The maker of the Bluetooth module (from the [address]), never the address itself. */
    override val identity: LinkIdentity
        get() = LinkIdentity.ofMac(address)
}
