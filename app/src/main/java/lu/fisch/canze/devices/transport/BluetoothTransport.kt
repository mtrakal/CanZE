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

import lu.fisch.canze.bluetooth.BluetoothManager;

/**
 * Classic Bluetooth (SPP) transport. The connection itself is still managed by the
 * BluetoothManager singleton (connect / retry logic lives there).
 */
public class BluetoothTransport implements ElmTransport {

    @Override
    public boolean connect() {
        return isConnected();
    }

    @Override
    public void disconnect() {
        BluetoothManager.getInstance().disconnect();
    }

    @Override
    public boolean isConnected() {
        return BluetoothManager.getInstance().isConnected();
    }

    @Override
    public int available() throws IOException {
        return BluetoothManager.getInstance().available();
    }

    @Override
    public int read() throws IOException {
        return BluetoothManager.getInstance().read();
    }

    @Override
    public void write(String message) {
        BluetoothManager.getInstance().write(message);
    }

    @Override
    public String getName() {
        return "BT";
    }
}
