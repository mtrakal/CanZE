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
package lu.fisch.canze.activities

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import java.security.InvalidParameterException
import java.util.Locale
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.R.string
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.androidauto.CanZeCarScreen.Companion.isActive
import lu.fisch.canze.bluetooth.BluetoothManager
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.devices.Device
import lu.fisch.canze.interfaces.FieldListener
import lu.fisch.canze.widgets.WidgetHost
import lu.fisch.canze.widgets.WidgetView

/**
 * Created by robertfisch on 30.09.2015.
 */
abstract class CanzeActivity :
    AppCompatActivity(),
    FieldListener,
    WidgetHost {
    private var iLeftMyOwn = false
    private var back = false

    protected var widgetView: Boolean = false

    override var widgetClicked: Boolean = false
    protected var doReStartQueueOnResume: Boolean = true

    protected var mOptionsMenu: Menu? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        // enable hardware acceleration, except for dubious Android versions
        /*if (Build.VERSION.SDK_INT != 26 && Build.VERSION.SDK_INT != 27) {
            getWindow().setFlags(
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED);
        }*/

        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this, backCallback)
        SystemUiCompat.applySafeSystemBars(this)

        // save the local theme do it can be used decoding colors for the graphs
        MainActivity.getInstance().localTheme = this.theme

        // display the home button (it will automatically act as a menu tap (onOption)
        val actionBar = supportActionBar
        if (actionBar != null) actionBar.setDisplayHomeAsUpEnabled(true)

        // reconnect device if needed (Bluetooth or USB)
        val device = MainActivity.device
        if (device != null) {
            if (!device.isConnected) {
                MainActivity.debug("CanzeActivity: restarting connection (" + MainActivity.deviceType + ")")
                (
                    Thread(object : Runnable {
                        override fun run() {
                            try {
                                if (!device.usesBluetoothManager()) {
                                    // USB / WiFi connect directly
                                    if (!device.connect()) {
                                        if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), string.message_CantConnect)
                                    }
                                } else {
                                    // For Bluetooth
                                    BluetoothManager.instance.connect()
                                }
                            } catch (e: InvalidParameterException) {
                                if (!isFinishing) MainActivity.toast(MainActivity.TOAST_NONE.toInt(), string.message_CantConnect)
                            }
                        }
                    })
                    ).start()
            }
        }
        MainActivity.debug("CanzeActivity: onCreate (" + this.javaClass.simpleName + ")")
    }

    fun setDoRestartQueueOnResume(start: Boolean) {
        doReStartQueueOnResume = start
    }

    override fun onPause() {
        super.onPause()
        MainActivity.debug("CanzeActivity: onPause")

        // stop here if we are in an activity with a halted poller
        if (!doReStartQueueOnResume) return

        // stop here if BT should stay on! (also while Android Auto shows CanZE)
        if (MainActivity.bluetoothBackgroundMode || isActive) {
            return
        }

        // if we have not pressed the back or home buton (finishing = leaving back to the main screen)
        if (!back && !isFinishing && !widgetClicked) {
            MainActivity.debug("CanzeActivity: onPause > stopBluetooth")
            // stop the background process, do NOT clear the queue, disconnect
            CanZeApplication.container.connectionManager.disconnect(reset = false)
        }
        if (!widgetClicked) {
            // remember we paused ourselves
            iLeftMyOwn = true
        }
        // stop the self propelled fields (i.e. GPS)
        selfPropelFields(false)
        // remove this activity from being a listener to field updates it subscribed itself to
        removeFieldListeners()
        // remove this activity from being a listener to debug events
        if (MainActivity.getInstance() != null) MainActivity.getInstance().setDebugListener(null)
    }

    override fun onResume() {
        super.onResume()
        // set the menu globally
        MainActivity.getInstance().setBluetoothMenuItem(mOptionsMenu)
        MainActivity.debug("CanzeActivity: onResume")
        // save the local theme do it can be used decoding colors for the graphs
        MainActivity.getInstance().localTheme = this.theme

        // when initlisteners is called, the activity adds the fields to the device queue
        // moved up because sef propelled fields need to already be added to subscribedFields
        // note that onResume (re)adds the fields, while onPause does not clear them out
        // this is done by onDestroy->removeFieldListeners
        initListeners()
        // start the self propelled fields (i.e. GPS)
        selfPropelFields(true)

        // if we paused ourselvers
        if (iLeftMyOwn && !widgetClicked) {
            MainActivity.debug("CanzeActivity: onResume > reloadBluetooth")
            // restart Bluetooth
            // jm moved to a thread to avoid ANR
            val t: Thread = object : Thread() {
                override fun run() {
                    CanZeApplication.container.connectionManager.connect()
                }
            }
            t.start()
            iLeftMyOwn = false
        }

        if (BluetoothManager.instance.isDummyMode) MainActivity.device?.initConnection()

        if (!widgetClicked) {
            MainActivity.debug("CanzeActivity: onResume > initWidgets")
            // initialise the widgets (if any present)
            initWidgets()
        }
        widgetClicked = false
    }

    override fun onDestroy() {
        MainActivity.debug("CanzeActivity: onDestroy")
        if (!widgetView) {
            // free the widget listerners
            freeWidgetListeners()
            // remove this activity from being a listener to field updates it subscribed itself to
            removeFieldListeners()
            if (isFinishing) {
                MainActivity.debug("CanzeActivity: onDestroy (finishing)")
                // clear filters
                MainActivity.device?.clearFields()
                // MainActivity.registerFields();
            }
        }
        super.onDestroy()
    }

    fun selfPropelFields(startStop: Boolean) {
        for (field in subscribedFields) {
            if (field.isSelfPropelled) {
                Fields.instance.selfPropel(field.responseId, startStop)
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        // save the menu. it is being set globally here and in resume to allow Bluetooth to change
        // it's appearance
        mOptionsMenu = menu
        // inflate the menu; this adds items to the action bar if it is present. Empty contains
        // only the bluetooth icon.
        menuInflater.inflate(R.menu.menu_empty, menu)
        // set the menu globally
        MainActivity.getInstance().setBluetoothMenuItem(mOptionsMenu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (!MainActivity.isSafe) return true // do nothing

        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        val id = item.itemId
        if (id == android.R.id.home) {
            back = true
            finish()
        }
        return super.onOptionsItemSelected(item)
    }

    // With targetSdk 36 (Android 16) onBackPressed() is no longer called (predictive back), so the
    // back flag stayed false and every return to the main screen disconnected the dongle.
    private val backCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            if (!MainActivity.isSafe) return // no navigation while driving in safe mode
            back = true
            finish()
        }
    }

    /** */
    private fun initWidgets() {
        val widgets = getWidgetViewArrayList(findViewById<View?>(android.R.id.content) as ViewGroup?)
        if (!widgets.isEmpty()) {
            // MainActivity.toast(R.string.toast_InitWidgets);
            Thread(object : Runnable {
                override fun run() {
                    // connect the widgets to the respective fields
                    // and add the filters to the reader
                    for (i in widgets.indices) {
                        val wv = widgets.get(i)
                        // connect widgets to fields
                        if (wv == null) {
                            throw ExceptionInInitializerError("CanzeActivity: initWidgets: Widget <" + i + "> is NULL!")
                        }
                        wv.setCanzeActivity(this@CanzeActivity)
                        MainActivity.debug("CanzeActivity: initWidgets: Widget: " + wv.getDrawable()?.title + " (" + wv.fieldSID + ")")
                    }
                }
            }).start()
        }
    }

    private fun freeWidgetListeners() {
        // free up the listener again
        val widgets = getWidgetViewArrayList(findViewById<View?>(R.id.table) as ViewGroup?)
        for (i in widgets.indices) {
            val wv = widgets.get(i)
            val sid: String? = wv.fieldSID
            if (sid != null) {
                val sids: Array<String?> = sid.split(",".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
                for (sid1 in sids) {
                    val field: Field? = MainActivity.fields.getBySID(sid1)
                    if (field != null) {
                        field.removeListener(wv.getDrawable())
                    }
                }
            }
        }
    }

    private fun getWidgetViewArrayList(viewGroup: ViewGroup?): ArrayList<WidgetView> {
        val result = ArrayList<WidgetView>()
        if (viewGroup != null) {
            for (i in 0..<viewGroup.childCount) {
                val v = viewGroup.getChildAt(i)
                if (v is ViewGroup) {
                    result.addAll(getWidgetViewArrayList(v))
                } else if (v is WidgetView) {
                    result.add(v)
                }
            }
        }
        return result
    }

    /******* activity field stuff  */
    private val subscribedFields = ArrayList<Field>()

    protected fun addField(sid: String?, intervalMs: Int = Device.INTERVAL_ASAP) {
        val field: Field? = MainActivity.fields.getBySID(sid)
        if (field != null) {
            if (!field.responseId.equals("999999")) {
                addField(field, intervalMs)
            }
        } else {
            MainActivity.debug(this.javaClass.simpleName + " (CanzeActivity): SID " + sid + " does not exist in class Fields")
            if (!isFinishing) {
                MainActivity.toast(
                    MainActivity.TOAST_NONE.toInt(),
                    String.format(Locale.getDefault(), MainActivity.getStringSingle(string.format_NoSid), this.javaClass.simpleName, sid),
                )
            }
        }
    }

    protected fun addField(field: Field?, intervalMs: Int = Device.INTERVAL_ASAP) {
        if (field != null && !field.responseId.equals("999999")) {
            // add a listener to the field
            field.addListener(this)
            // register it in the queue // enable it to self propel
            MainActivity.device?.addActivityField(field, intervalMs)
            // remember this field has been added (filter out doubles)
            if (!subscribedFields.contains(field)) subscribedFields.add(field)
        }
    }

    private fun removeFieldListeners() {
        // free up the listeners again
        for (field in subscribedFields) {
            field.removeListener(this)
        }
        subscribedFields.clear()
    }

    fun dropDebugMessage(msg: String?) {
        runOnUiThread(object : Runnable {
            override fun run() {
                val tv = findViewById<TextView?>(R.id.textDebug)
                if (tv != null) tv.setText(msg)
            }
        })
    }

    fun appendDebugMessage(msg: String?) {
        runOnUiThread(object : Runnable {
            override fun run() {
                val tv = findViewById<TextView?>(R.id.textDebug)
                if (tv != null) {
                    val newMsg = tv.text.toString() + " " + msg
                    tv.text = newMsg
                }
            }
        })
    }

    override fun onFieldUpdateEvent(field: Field) {
        // empty --> descents should override this
    }

    protected abstract fun initListeners()
}
