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

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.BluetoothStatusCodes;
import android.content.Context;
import android.os.Build;

import androidx.annotation.NonNull;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import lu.fisch.canze.activities.MainActivity;

/**
 * Bluetooth Low Energy transport for BLE ELM327 dongles (Vgate iCar Pro BLE, Veepeak BLE,
 * vLinker, most "BLE 4.0" clones). These are not paired, they are found by a scan and
 * addressed as "BLE:AA:BB:CC:DD:EE:FF".
 *
 * GATT is asynchronous, the ELM327 driver is not: every step of the connect sequence and every
 * written packet waits for its callback.
 */
@SuppressLint("MissingPermission") // BLUETOOTH_CONNECT is requested by MainActivity, SecurityException is caught
public class BleTransport implements ElmTransport {

    public static final String ADDRESS_PREFIX = "BLE:";
    private static final int CONNECT_TIMEOUT = 10000;
    private static final int STEP_TIMEOUT = 5000;
    private static final int WRITE_TIMEOUT = 1000;
    private static final int WRITE_ATTEMPTS = 5;
    private static final int WRITE_RETRY_DELAY = 20;
    // the default ATT MTU of 23 leaves 20 bytes per packet. Ask for more, accept what we get
    private static final int DESIRED_MTU = 185;

    private final String macAddress;
    private volatile BluetoothGatt gatt;
    private volatile BluetoothGattCharacteristic writeCharacteristic;
    private volatile int writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT;
    private volatile int packetSize = 20;
    private volatile boolean connected = false;

    private final ArrayDeque<Byte> rxQueue = new ArrayDeque<>();
    private final Semaphore writeDone = new Semaphore(0);
    private volatile CountDownLatch step;
    private volatile boolean stepSuccess;

    public BleTransport(String address) {
        String mac = address == null ? "" : address.trim();
        if (mac.toUpperCase().startsWith(ADDRESS_PREFIX)) mac = mac.substring(ADDRESS_PREFIX.length());
        macAddress = mac.toUpperCase();
    }

    private final BluetoothGattCallback callback = new BluetoothGattCallback() {
        @Override
        public void onConnectionStateChange(BluetoothGatt g, int status, int newState) {
            MainActivity.debug("BLE: connection state " + newState + ", status " + status);
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                finishStep(true);
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                connected = false;
                writeDone.release();
                finishStep(false);
            }
        }

        @Override
        public void onServicesDiscovered(BluetoothGatt g, int status) {
            finishStep(status == BluetoothGatt.GATT_SUCCESS);
        }

        @Override
        public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor descriptor, int status) {
            finishStep(status == BluetoothGatt.GATT_SUCCESS);
        }

        @Override
        public void onMtuChanged(BluetoothGatt g, int mtu, int status) {
            if (status == BluetoothGatt.GATT_SUCCESS) packetSize = mtu - 3;
            MainActivity.debug("BLE: MTU " + mtu + ", status " + status + ", packet size " + packetSize);
            finishStep(status == BluetoothGatt.GATT_SUCCESS);
        }

        @Override
        public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic characteristic, int status) {
            writeDone.release();
        }

        // Android 13+ calls both variants, so each one only handles its own API level

        @Override
        public void onCharacteristicChanged(@NonNull BluetoothGatt g, @NonNull BluetoothGattCharacteristic characteristic, @NonNull byte[] value) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) received(value);
        }

        @Override
        @SuppressWarnings("deprecation")
        public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic characteristic) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) received(characteristic.getValue());
        }
    };

    private void received(byte[] value) {
        if (value == null) return;
        synchronized (rxQueue) {
            for (byte b : value) rxQueue.add(b);
        }
    }

    private void startStep() {
        stepSuccess = false;
        step = new CountDownLatch(1);
    }

    private void finishStep(boolean success) {
        CountDownLatch latch = step;
        stepSuccess = success;
        if (latch != null) latch.countDown();
    }

    private boolean awaitStep(int timeout) throws InterruptedException {
        return step.await(timeout, TimeUnit.MILLISECONDS) && stepSuccess;
    }

    @Override
    public synchronized boolean connect() {
        if (isConnected()) return true;
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null || !adapter.isEnabled()) {
            MainActivity.debug("BLE: Bluetooth not available or not enabled");
            return false;
        }
        try {
            Context context = MainActivity.getInstance().getApplicationContext();
            BluetoothDevice device = adapter.getRemoteDevice(macAddress);
            adapter.cancelDiscovery();

            MainActivity.debug("BLE: connecting to " + macAddress);
            startStep();
            gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE);
            if (gatt == null || !awaitStep(CONNECT_TIMEOUT)) return fail("connect failed");

            // some stacks drop the discovery when it is started right after connecting
            Thread.sleep(300);
            startStep();
            if (!gatt.discoverServices() || !awaitStep(STEP_TIMEOUT)) return fail("service discovery failed");

            List<BleUart.Characteristic> found = new ArrayList<>();
            for (BluetoothGattService service : gatt.getServices()) {
                for (BluetoothGattCharacteristic c : service.getCharacteristics()) {
                    found.add(new BleUart.Characteristic(service.getUuid(), c.getUuid(), c.getProperties()));
                    MainActivity.debug("BLE: service " + service.getUuid() + " characteristic " + c.getUuid() + " properties " + c.getProperties());
                }
            }
            BleUart.Channel channel = BleUart.pickChannel(found);
            if (channel == null) return fail("no serial service found, is this an OBD dongle?");
            MainActivity.debug("BLE: notify " + channel.notify.uuid + ", write " + channel.write.uuid);

            BluetoothGattCharacteristic notifyCharacteristic = gatt.getService(channel.notify.service).getCharacteristic(channel.notify.uuid);
            writeCharacteristic = gatt.getService(channel.write.service).getCharacteristic(channel.write.uuid);
            writeType = (channel.write.properties & BleUart.PROPERTY_WRITE_NO_RESPONSE) != 0
                    ? BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                    : BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT;

            if (!enableNotifications(notifyCharacteristic)) return fail("enabling notifications failed");

            // a bigger MTU is nice to have, not a must
            startStep();
            if (gatt.requestMtu(DESIRED_MTU)) awaitStep(STEP_TIMEOUT);

            clear();
            connected = true;
            MainActivity.debug("BLE: connected");
            return true;
        } catch (SecurityException e) {
            return fail("missing Bluetooth permission: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            return fail("invalid address " + macAddress);
        } catch (InterruptedException e) {
            return fail("interrupted");
        }
    }

    @SuppressWarnings("deprecation")
    private boolean enableNotifications(BluetoothGattCharacteristic characteristic) throws InterruptedException {
        if (!gatt.setCharacteristicNotification(characteristic, true)) return false;
        BluetoothGattDescriptor descriptor = characteristic.getDescriptor(BleUart.CLIENT_CHARACTERISTIC_CONFIG);
        if (descriptor == null) return true; // nothing to configure, notifications may just work
        byte[] value = (characteristic.getProperties() & BleUart.PROPERTY_NOTIFY) != 0
                ? BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                : BluetoothGattDescriptor.ENABLE_INDICATION_VALUE;
        startStep();
        boolean started;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            started = gatt.writeDescriptor(descriptor, value) == BluetoothStatusCodes.SUCCESS;
        } else {
            descriptor.setValue(value);
            started = gatt.writeDescriptor(descriptor);
        }
        return started && awaitStep(STEP_TIMEOUT);
    }

    private boolean fail(String reason) {
        MainActivity.debug("BLE: " + reason);
        disconnect();
        return false;
    }

    private void clear() {
        synchronized (rxQueue) {
            rxQueue.clear();
        }
    }

    @Override
    public synchronized void disconnect() {
        connected = false;
        BluetoothGatt g = gatt;
        gatt = null;
        writeCharacteristic = null;
        if (g != null) {
            try {
                g.disconnect();
                g.close();
            } catch (SecurityException e) {
                MainActivity.debug("BLE: disconnect failed: " + e.getMessage());
            }
        }
        writeDone.release();
        clear();
    }

    @Override
    public boolean isConnected() {
        return connected && gatt != null;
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
    @SuppressWarnings("deprecation")
    public synchronized void write(String message) {
        BluetoothGatt g = gatt;
        BluetoothGattCharacteristic characteristic = writeCharacteristic;
        if (!connected || g == null || characteristic == null) return;
        try {
            for (byte[] packet : BleUart.chunk(message.getBytes(), packetSize)) {
                writeDone.drainPermits();
                boolean started = false;
                // the GATT queue refuses a write while it is busy (e.g. a notification is
                // being delivered), so retry a few times before giving up
                for (int attempt = 0; attempt < WRITE_ATTEMPTS && !started; attempt++) {
                    if (attempt > 0) Thread.sleep(WRITE_RETRY_DELAY);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        started = g.writeCharacteristic(characteristic, packet, writeType) == BluetoothStatusCodes.SUCCESS;
                    } else {
                        characteristic.setWriteType(writeType);
                        characteristic.setValue(packet);
                        started = g.writeCharacteristic(characteristic);
                    }
                }
                if (!started) {
                    MainActivity.debug("BLE: write not started");
                    return;
                }
                // one write at a time, GATT drops writes issued while another one is pending
                if (!writeDone.tryAcquire(WRITE_TIMEOUT, TimeUnit.MILLISECONDS)) {
                    MainActivity.debug("BLE: write timeout");
                    return;
                }
            }
        } catch (SecurityException | InterruptedException e) {
            MainActivity.debug("BLE: write failed: " + e.getMessage());
        }
    }

    @Override
    public String getName() {
        return "BLE " + macAddress;
    }

    @Override
    public int extraLatency() {
        // connection interval + notification delivery: multi frame answers came ~750 ms late
        return 1000;
    }
}
