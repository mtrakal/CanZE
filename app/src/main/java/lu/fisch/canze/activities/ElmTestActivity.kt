package lu.fisch.canze.activities

import android.os.Bundle
import android.widget.TextView
import java.util.function.Consumer
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.R.string
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.actors.Message
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.devices.Device
import lu.fisch.canze.devices.ELM327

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
class ElmTestActivity : CanzeActivity() {
    private var textView: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_elm_test)
        textView = findViewById<TextView>(R.id.textResult)

        Thread(object : Runnable {
            override fun run() {
                appendResult(MainActivity.getStringSingle(string.message_PollerStopping))

                // stop the poller thread
                CanZeApplication.container.connectionManager.stopPoller()

                // Ensure device is initialized
                if (MainActivity.device == null) {
                    appendResult("\nDevice is null, initializing...\n")
                    // Try to reload settings to create device
                    MainActivity.getInstance().runOnUiThread(object : Runnable {
                        override fun run() {
                            MainActivity.getInstance().loadSettings()
                        }
                    })
                    // Wait a bit for device to be created
                    try {
                        Thread.sleep(500)
                    } catch (e: InterruptedException) {
                        // ignore
                    }

                    if (MainActivity.device == null) {
                        appendResult(MainActivity.getStringSingle(string.message_NoConnection))
                        appendResult("\nDevice could not be initialized. Please check settings.\n")
                        return
                    }
                }

                // USB / WiFi devices can be connected right here, Bluetooth is handled by the BluetoothManager
                val device = MainActivity.device ?: return // checked above, read once
                if (!device.isConnected && !device.usesBluetoothManager()) {
                    appendResult(MainActivity.getStringSingle(string.message_Connecting) + "\n")
                    device.connect()
                    // connecting starts the poller, which must not talk to the dongle during the test
                    device.stopAndJoin()
                }

                if (!device.isConnected) {
                    appendResult(MainActivity.getStringSingle(string.message_NoConnection))
                    return
                }

                doTest()

                // raw answers of the dongle, to find out why a test failed (also in the debug log)
                if (device is ELM327) {
                    appendResult("\n\nDongle diagnostics (raw answers):\n")
                    device.runDiagnostics(
                        Consumer { line: String? ->
                            MainActivity.debug("Diagnostics: " + line!!.trim { it <= ' ' })
                            appendResult(line)
                        },
                    )
                    appendResult("\nDiagnostics done.\n")
                }
            }
        }).start()
    }

    override fun initListeners() {}

    private fun doTest() {
        var field: Field?
        var message: Message?
        var backRes: String?
        clearResult()

        appendResult(string.message_SendingInit)
        if (MainActivity.device?.initDevice(1) != true) {
            appendResult(MainActivity.getStringSingle(string.message_InitFailed))
            appendResult(MainActivity.getStringSingle(string.message_Problem) + MainActivity.device?.lastInitProblem + "\n")
            return
        }
        appendResult(string.message_ExpectedResult)

        appendResult(string.message_PrepIsoTp)
        // a simple ISO-TP field: TDB (cluster) on the ZOE, EVC on the Spring
        field = Fields.instance.getBySID(if (MainActivity.isSpring) "7ec.6180.144" else "763.6180.144")
        if (field == null) {
            appendResult(string.message_FieldNotExists)
            return
        }
        message = MainActivity.device?.requestFrame(field.frame)
        if (message == null || message.isError) {
            appendResult((message?.getError() ?: "no device") + "\n")
            return
        }
        backRes = message.getData()
        if (backRes == "") {
            appendResult(string.message_ResultEmpty)
            return
        }
        if (!backRes.startsWith("6180")) {
            appendResult(MainActivity.getStringSingle(string.message_UnexpectedResult) + backRes.replace('\r', '•') + "]\n")
            return
        }
        appendResult(string.message_ExpectedResult)
        appendResult("")

        if (MainActivity.altFieldsMode) {
            appendResult(string.message_NoFreeTesting)
            appendResult(string.message_DevicePassed)
            return
        }

        appendResult(string.message_PrepFree)
        field = Fields.instance.getBySID("4f8.4")
        if (field == null) {
            appendResult(string.message_FieldNotExists)
            return
        }
        message = MainActivity.device?.requestFrame(field.frame)
        if (message == null || message.isError) {
            appendResult(string.message_MessageNull)
            return
        }
        backRes = message.getData()
        if (backRes == "") {
            appendResult(string.message_ResultEmpty)
            return
        }
        // if (backRes.length() != 10) {
        if (backRes.startsWith("-")) {
            appendResult(MainActivity.getStringSingle(string.message_UnexpectedResult) + backRes.replace('\r', '•') + "]\n")
            return
        }
        appendResult(string.message_ExpectedResult)

        appendResult(string.message_DevicePassed)
    }

    // Ensure all UI updates are done on the UiThread
    private fun clearResult() {
        runOnUiThread(object : Runnable {
            override fun run() {
                textView?.text = ""
            }
        })
    }

    private fun appendResult(str: String?) {
        val localStr = str
        runOnUiThread(object : Runnable {
            override fun run() {
                textView?.append(localStr)
            }
        })
    }

    private fun appendResult(strResource: Int) {
        val localStr: String = MainActivity.getStringSingle(strResource)
        runOnUiThread(object : Runnable {
            override fun run() {
                textView?.append(localStr)
            }
        })
    }

    // UI elements
    override fun onDestroy() {
        // restart the poller
        CanZeApplication.container.connectionManager.startPoller()

        super.onDestroy()
    }
}
