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
import lu.fisch.canze.domain.elmtest.LinkIdentity

/**
 * Byte pipe to an ELM327 compatible dongle. The ELM327 protocol driver only talks to this
 * interface, so the same (single) protocol implementation is used for Bluetooth, USB and WiFi.
 */
interface ElmTransport {
    /**
     * Open the connection. Blocking, never call from the UI thread.
     * Transports that are connected by someone else (Bluetooth via BluetoothManager) just
     * return their current state.
     */
    fun connect(): Boolean

    fun disconnect()

    val isConnected: Boolean

    /** number of bytes that can be read without blocking  */
    @Throws(IOException::class)
    fun available(): Int

    /** read one byte, -1 if nothing could be read  */
    @Throws(IOException::class)
    fun read(): Int

    fun write(message: String)

    /** human readable name for logs  */
    val name: String

    /**
     * Extra time (ms) to wait for the first byte of an answer on slow links, on top of the
     * protocol timeout.
     */
    fun extraLatency(): Int = 0

    /** What the link tells about the dongle's hardware (for the dongle statistics), known once connected. */
    val identity: LinkIdentity get() = LinkIdentity()
}
