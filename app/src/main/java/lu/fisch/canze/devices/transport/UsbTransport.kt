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

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbManager;
import android.os.Build;

import androidx.core.content.ContextCompat;

import com.hoho.android.usbserial.driver.UsbSerialDriver;
import com.hoho.android.usbserial.driver.UsbSerialPort;
import com.hoho.android.usbserial.driver.UsbSerialProber;
import com.hoho.android.usbserial.util.SerialInputOutputManager;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.List;

import lu.fisch.canze.activities.MainActivity;
import lu.fisch.canze.devices.Device;

/**
 * USB serial transport (FTDI, CH340, CP210x, PL2303, CDC-ACM through usb-serial-for-android).
 * Address format: "USB:deviceId:portNumber".
 *
 * ELM327 clones do not agree on a baud rate (38400 is the ELM default, but 9600, 57600,
 * 115200 and others are common), so the rate is detected by probing for the ELM prompt.
 */
public class UsbTransport implements ElmTransport {

    public static final String ADDRESS_PREFIX = "USB:";
    private static final String ACTION_USB_PERMISSION = "lu.fisch.canze.USB_PERMISSION";
    private static final int[] BAUD_RATES = {38400, 115200, 9600, 57600, 230400, 500000};
    private static final int WRITE_TIMEOUT = 1000;

    private final String address;
    private UsbSerialPort usbPort;
    private UsbDeviceConnection connection;
    private SerialInputOutputManager ioManager;
    private final ArrayDeque<Byte> rxQueue = new ArrayDeque<>();
    private static int lastWorkingBaudRate = BAUD_RATES[0];
    private static final long PERMISSION_REQUEST_INTERVAL = 30000;
    private static long lastPermissionRequest = 0;

    public UsbTransport(String address) {
        this.address = address;
    }

    @Override
    public synchronized boolean connect() {
        if (isConnected()) return true;
        try {
            if (address == null || !address.startsWith(ADDRESS_PREFIX)) {
                MainActivity.debug("USB: No USB device configured in settings");
                return false;
            }
            // "USB:deviceId:port"; older versions stored the label here, which then falls back to
            // the only serial device present below
            int savedDeviceId = -1;
            int savedPortNumber = 0;
            String[] parts = address.split(":");
            try {
                savedDeviceId = Integer.parseInt(parts[1].trim());
                savedPortNumber = Integer.parseInt(parts[2].trim());
            } catch (RuntimeException e) {
                MainActivity.debug("USB: Invalid USB device address format: " + address);
            }

            Context context = MainActivity.getInstance();
            UsbManager usbManager = (UsbManager) context.getSystemService(Context.USB_SERVICE);
            if (usbManager == null) {
                MainActivity.debug("USB: UsbManager not available");
                return false;
            }

            UsbSerialPort selectedPort = null;
            List<UsbSerialDriver> drivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager);
            for (UsbSerialDriver driver : drivers) {
                if (driver.getDevice().getDeviceId() != savedDeviceId) continue;
                for (UsbSerialPort port : driver.getPorts()) {
                    if (port.getPortNumber() == savedPortNumber) selectedPort = port;
                }
            }
            // device ids change on every re-plug, so fall back to the only serial device present
            if (selectedPort == null && drivers.size() == 1 && !drivers.get(0).getPorts().isEmpty()) {
                MainActivity.debug("USB: configured device id not found, using the only USB serial device present");
                selectedPort = drivers.get(0).getPorts().get(0);
            }
            if (selectedPort == null) {
                MainActivity.debug("USB: Configured USB device not found (deviceId=" + savedDeviceId + ", port=" + savedPortNumber + ")");
                return false;
            }

            UsbDevice usbDevice = selectedPort.getDriver().getDevice();
            if (!usbManager.hasPermission(usbDevice)) {
                // Do not wait for the answer here: the permission dialog pauses the activity, which
                // disconnects the device (and would block on this lock). The answer arrives as a
                // broadcast, which connects again (see permissionReceiver).
                long now = System.currentTimeMillis();
                if (now - lastPermissionRequest > PERMISSION_REQUEST_INTERVAL) {
                    lastPermissionRequest = now;
                    MainActivity.debug("USB: No permission for device, requesting permission");
                    registerPermissionReceiver(context);
                    // mutable, so the system can add EXTRA_PERMISSION_GRANTED
                    int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0;
                    PendingIntent permissionIntent = PendingIntent.getBroadcast(context, 0,
                            new Intent(ACTION_USB_PERMISSION).setPackage(context.getPackageName()), flags);
                    usbManager.requestPermission(usbDevice, permissionIntent);
                } else {
                    // the dialog is still open, or was answered moments ago: do not open another one
                    MainActivity.debug("USB: No permission yet, waiting for the permission dialog");
                }
                return false;
            }

            connection = usbManager.openDevice(usbDevice);
            if (connection == null) {
                MainActivity.debug("USB: Failed to open device connection");
                return false;
            }
            usbPort = selectedPort;
            usbPort.open(connection);
            usbPort.setParameters(lastWorkingBaudRate, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE);
            // several CH340 / FTDI based cables only pass data when DTR/RTS are asserted
            try {
                usbPort.setDTR(true);
                usbPort.setRTS(true);
            } catch (IOException | UnsupportedOperationException e) {
                MainActivity.debug("USB: DTR/RTS not supported: " + e.getMessage());
            }

            ioManager = new SerialInputOutputManager(usbPort, new SerialInputOutputManager.Listener() {
                @Override
                public void onNewData(byte[] data) {
                    synchronized (rxQueue) {
                        for (byte b : data) rxQueue.add(b);
                    }
                }

                @Override
                public void onRunError(Exception e) {
                    MainActivity.debug("USB: IO error: " + e.getMessage());
                    disconnect();
                }
            });
            ioManager.start();

            detectBaudRate();
            MainActivity.debug("USB: Connected (deviceId=" + savedDeviceId + ", port=" + savedPortNumber + ", baud=" + lastWorkingBaudRate + ")");
            return true;
        } catch (Exception e) {
            MainActivity.debug("USB: Connection error: " + e.getMessage());
            disconnect();
            return false;
        }
    }

    private static boolean permissionReceiverRegistered = false;

    /**
     * Connects the current device once the user granted the USB permission. Waiting for the
     * activity to resume is not enough: it can resume (other system dialogs) before the answer.
     */
    private static synchronized void registerPermissionReceiver(Context context) {
        if (permissionReceiverRegistered) return;
        permissionReceiverRegistered = true;
        ContextCompat.registerReceiver(context.getApplicationContext(), new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {
                boolean granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false);
                MainActivity.debug("USB: permission " + (granted ? "granted" : "denied"));
                if (!granted) {
                    MainActivity.toast(MainActivity.TOAST_NONE, "USB permission denied. CanZE can't use the dongle.");
                    return;
                }
                Device device = MainActivity.device;
                if (device != null && !device.usesBluetoothManager() && !device.isConnected()) {
                    new Thread(device::connect).start();
                }
            }
        }, new IntentFilter(ACTION_USB_PERMISSION), ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    /**
     * Send ATI and wait for the ELM prompt. Try the last working rate first. (A bare CR is not
     * enough: it repeats the last command, and clones stay silent on it right after a reset.)
     */
    private void detectBaudRate() throws IOException, InterruptedException {
        if (probe(lastWorkingBaudRate)) return;
        for (int baud : BAUD_RATES) {
            if (baud != lastWorkingBaudRate && probe(baud)) return;
        }
        MainActivity.debug("USB: no ELM prompt at any baud rate, keeping " + lastWorkingBaudRate);
        usbPort.setParameters(lastWorkingBaudRate, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE);
    }

    private boolean probe(int baud) throws IOException, InterruptedException {
        usbPort.setParameters(baud, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE);
        Thread.sleep(50);
        clear();
        write("ati\r");
        for (int waited = 0; waited < 500; waited += 20) {
            Thread.sleep(20);
            synchronized (rxQueue) {
                for (Byte b : rxQueue) {
                    if (b == '>') {
                        MainActivity.debug("USB: ELM prompt found at " + baud + " baud");
                        lastWorkingBaudRate = baud;
                        rxQueue.clear();
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void clear() {
        synchronized (rxQueue) {
            rxQueue.clear();
        }
    }

    @Override
    public synchronized void disconnect() {
        if (ioManager != null) {
            ioManager.setListener(null);
            ioManager.stop();
            ioManager = null;
        }
        try {
            if (usbPort != null && usbPort.isOpen()) usbPort.close();
        } catch (IOException e) {
            MainActivity.debug("USB: Disconnect error: " + e.getMessage());
        }
        usbPort = null;
        if (connection != null) {
            connection.close();
            connection = null;
        }
        clear();
    }

    @Override
    public boolean isConnected() {
        return usbPort != null && connection != null;
    }

    @Override
    public int available() {
        synchronized (rxQueue) {
            return rxQueue.size();
        }
    }

    @Override
    public int read() {
        synchronized (rxQueue) {
            Byte b = rxQueue.poll();
            return b == null ? -1 : (b & 0xff);
        }
    }

    @Override
    public void write(String message) {
        UsbSerialPort port = usbPort;
        if (port == null) return;
        try {
            port.write(message.getBytes(), WRITE_TIMEOUT);
        } catch (IOException e) {
            MainActivity.debug("USB: Write error: " + e.getMessage());
        }
    }

    @Override
    public String getName() {
        return "USB";
    }
}
