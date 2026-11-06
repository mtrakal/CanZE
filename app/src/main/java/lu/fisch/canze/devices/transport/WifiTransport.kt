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

package lu.fisch.canze.devices.transport;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

import lu.fisch.canze.activities.MainActivity;

/**
 * WiFi ELM327 dongles are a raw TCP socket. Almost all clones use 192.168.0.10:35000,
 * some 192.168.0.123:35000 or 192.168.1.10:35000.
 */
public class WifiTransport implements ElmTransport {

    public static final String ADDRESS_PREFIX = "WIFI:";
    public static final String DEFAULT_HOST = "192.168.0.10";
    public static final int DEFAULT_PORT = 35000;
    private static final int CONNECT_TIMEOUT = 5000;

    private final String host;
    private final int port;
    private Socket socket;
    private InputStream inputStream;
    private OutputStream outputStream;

    public WifiTransport(String address) {
        String hostPort = address == null ? "" : address.trim();
        if (hostPort.toUpperCase().startsWith(ADDRESS_PREFIX)) hostPort = hostPort.substring(ADDRESS_PREFIX.length());
        // the address field may contain a label line ("WiFi ELM327\n192.168...")
        if (hostPort.contains("\n")) hostPort = hostPort.substring(hostPort.lastIndexOf('\n') + 1).trim();
        String h = DEFAULT_HOST;
        int p = DEFAULT_PORT;
        if (!hostPort.isEmpty()) {
            int colon = hostPort.lastIndexOf(':');
            if (colon > 0) {
                h = hostPort.substring(0, colon);
                try {
                    p = Integer.parseInt(hostPort.substring(colon + 1));
                } catch (NumberFormatException e) {
                    p = DEFAULT_PORT;
                }
            } else {
                h = hostPort;
            }
        }
        host = h;
        port = p;
    }

    @Override
    public synchronized boolean connect() {
        if (isConnected()) return true;
        try {
            MainActivity.debug("WiFi: connecting to " + host + ":" + port);
            socket = new Socket();
            socket.setTcpNoDelay(true);
            socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT);
            inputStream = socket.getInputStream();
            outputStream = socket.getOutputStream();
            MainActivity.debug("WiFi: connected");
            return true;
        } catch (IOException | IllegalArgumentException e) {
            MainActivity.debug("WiFi: connect failed: " + e.getMessage());
            disconnect();
            return false;
        }
    }

    @Override
    public synchronized void disconnect() {
        try {
            if (socket != null) socket.close();
        } catch (IOException e) {
            // ignore
        }
        socket = null;
        inputStream = null;
        outputStream = null;
    }

    @Override
    public boolean isConnected() {
        Socket s = socket;
        return s != null && s.isConnected() && !s.isClosed();
    }

    @Override
    public int available() throws IOException {
        InputStream in = inputStream;
        return in == null ? 0 : in.available();
    }

    @Override
    public int read() throws IOException {
        InputStream in = inputStream;
        return in == null ? -1 : in.read();
    }

    @Override
    public void write(String message) {
        OutputStream out = outputStream;
        if (out == null) return;
        try {
            out.write(message.getBytes());
            out.flush();
        } catch (IOException e) {
            MainActivity.debug("WiFi: write failed: " + e.getMessage());
            disconnect();
        }
    }

    @Override
    public String getName() {
        return "WiFi " + host + ":" + port;
    }
}
