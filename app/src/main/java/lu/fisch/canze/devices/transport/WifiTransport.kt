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
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger

/**
 * WiFi ELM327 dongles are a raw TCP socket. Almost all clones use 192.168.0.10:35000,
 * some 192.168.0.123:35000 or 192.168.1.10:35000.
 */
class WifiTransport @JvmOverloads constructor(
    address: String?,
    private val logger: Logger = AppLog,
) : ElmTransport {
    private val host: String
    private val port: Int
    private var socket: Socket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null

    init {
        var hostPort = if (address == null) "" else address.trim { it <= ' ' }
        if (hostPort.uppercase(Locale.getDefault()).startsWith(ADDRESS_PREFIX)) hostPort = hostPort.substring(ADDRESS_PREFIX.length)
        // the address field may contain a label line ("WiFi ELM327\n192.168...")
        if (hostPort.contains("\n")) hostPort = hostPort.substring(hostPort.lastIndexOf('\n') + 1).trim { it <= ' ' }
        var h: String = DEFAULT_HOST
        var p: Int = DEFAULT_PORT
        if (!hostPort.isEmpty()) {
            val colon = hostPort.lastIndexOf(':')
            if (colon > 0) {
                h = hostPort.substring(0, colon)
                try {
                    p = hostPort.substring(colon + 1).toInt()
                } catch (e: NumberFormatException) {
                    p = DEFAULT_PORT
                }
            } else {
                h = hostPort
            }
        }
        host = h
        port = p
    }

    @Synchronized
    override fun connect(): Boolean {
        if (isConnected) return true
        try {
            logger.i("WiFi: connecting to " + host + ":" + port)
            val s = Socket()
            socket = s
            s.tcpNoDelay = true
            s.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT)
            inputStream = s.getInputStream()
            outputStream = s.getOutputStream()
            logger.i("WiFi: connected")
            return true
        } catch (e: IOException) {
            logger.w("WiFi: connect failed: " + e.message)
            disconnect()
            return false
        } catch (e: IllegalArgumentException) {
            logger.w("WiFi: connect failed: " + e.message)
            disconnect()
            return false
        }
    }

    @Synchronized
    override fun disconnect() {
        try {
            socket?.close()
        } catch (e: IOException) {
            // ignore
        }
        socket = null
        inputStream = null
        outputStream = null
    }

    override val isConnected: Boolean
        get() {
            val s = socket
            return s != null && s.isConnected && !s.isClosed
        }

    @Throws(IOException::class)
    override fun available(): Int {
        val `in` = inputStream
        return if (`in` == null) 0 else `in`.available()
    }

    @Throws(IOException::class)
    override fun read(): Int {
        val `in` = inputStream
        return if (`in` == null) -1 else `in`.read()
    }

    override fun write(message: String) {
        val out = outputStream
        if (out == null) return
        try {
            out.write(message.toByteArray())
            out.flush()
        } catch (e: IOException) {
            logger.w("WiFi: write failed: " + e.message)
            disconnect()
        }
    }

    override val name: String
        get() = "WiFi $host:$port"

    companion object {
        const val ADDRESS_PREFIX: String = "WIFI:"
        const val DEFAULT_HOST: String = "192.168.0.10"
        const val DEFAULT_PORT: Int = 35000
        private const val CONNECT_TIMEOUT = 5000
    }
}
