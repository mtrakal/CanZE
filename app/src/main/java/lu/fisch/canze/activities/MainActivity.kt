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

import android.Manifest
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.content.res.Resources.NotFoundException
import android.content.res.Resources.Theme
import android.graphics.Point
import android.graphics.drawable.AnimationDrawable
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Process
import android.text.Html
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.ActionBar
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.viewpager.widget.ViewPager
import androidx.viewpager.widget.ViewPager.SimpleOnPageChangeListener
import java.io.File
import java.util.Locale
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.launch
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.R
import lu.fisch.canze.R.string
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.actors.Frames
import lu.fisch.canze.androidauto.AaDemoManager
import lu.fisch.canze.androidauto.CanZeCarScreen.Companion.isActive
import lu.fisch.canze.bluetooth.BluetoothManager
import lu.fisch.canze.classes.ActivityRegistry
import lu.fisch.canze.classes.Crashlytics
import lu.fisch.canze.classes.DataLogger
import lu.fisch.canze.classes.DebugLogger
import lu.fisch.canze.classes.ForegroundCheckTask
import lu.fisch.canze.data.logging.AndroidLogger
import lu.fisch.canze.database.CanzeDataSource
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.devices.CanSee
import lu.fisch.canze.devices.Device
import lu.fisch.canze.devices.ELM327
import lu.fisch.canze.devices.ELM327.Companion.setDirectConnectionListener
import lu.fisch.canze.devices.Http
import lu.fisch.canze.devices.transport.BleTransport
import lu.fisch.canze.devices.transport.UsbTransport
import lu.fisch.canze.devices.transport.WifiTransport
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.messages.AppMessages
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.interfaces.BluetoothEvent
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener
import lu.fisch.canze.ui.AppSectionsPagerAdapter
import me.drakeet.support.toast.ToastCompat

//import com.google.firebase.crashlytics.FirebaseCrashlytics;
class MainActivity : AppCompatActivity(), FieldListener /*, android.support.v7.app.ActionBar.TabListener */ {
    // private StringBuilder sb = new StringBuilder();
    // private String buffer = "";
    // private int count;
    // private long start;
    private val settings: SharedPreferences by lazy { getSharedPreferences(PREFERENCES_FILE, 0) }

    private var visible = true
    var leaveBluetoothOn: Boolean = false
    private var returnFromWidget = false

    private var debugListener: DebugListener? = null

    var localTheme: Theme? = null
        get() {
            if (field == null) return this.theme // we can't do better than this. So still default to something in the Color.decode

            return field
        }

    // bluetooth stuff
    private var bluetoothMenutItem: MenuItem? = null
    protected var mOptionsMenu: Menu? = null // needed to find BT symbol
    private var mBtState: Int = BLUETOOTH_SEARCH

    private var storageGranted = false
    private val btConnectGranted = false
    private val btLocationGranted = false
    private var startAnotherFragmentIndex = -2

    //The BroadcastReceiver that listens for bluetooth broadcasts
    private val broadcastReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent) {
            val action = intent.action

            // BluetoothDevice bluetoothDevice = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            if (BluetoothDevice.ACTION_ACL_DISCONNECTED == action) {
                //Device has disconnected

                // only resume if this activity is also visible
                // jm: changed to always stop the poller and show state change
                // but only onResume if we are visible
                //if (visible) {
                // stop the poller

                device?.stopAndJoin()

                // inform user
                // setTitle(TAG + " - disconnected");
                showBluetoothState(BLUETOOTH_DISCONNECTED)
                if (!isFinishing) {
                    toast(string.toast_BluetoothLost)
                }

                try {
                    // check if application is in foreground
                    // OR
                    // we use background mode
                    if ((ForegroundCheckTask()).execute(context).get() == true
                        ||
                        bluetoothBackgroundMode == true
                    ) {
                        // try to reconnect
                        (Thread(object : Runnable {
                            override fun run() {
                                reloadBluetooth(false)
                            }
                        })).start()
                    } else toast("CanZE is sleeping ...")
                } catch (e: ExecutionException) {
                    toast(e.message ?: e.toString())
                } catch (e: InterruptedException) {
                    toast(e.message ?: e.toString())
                }


                //if (visible) onResume();
                //}
            }
        }
    }

    fun loadSettings() {
        debug("MainActivity: loadSettings")
        try {
            // First, migrate old settings if needed
            SettingsActivity.convertOldSettings(settings)

            versionChangeCheck(settings)
            bluetoothDeviceName = settings.getString(SettingsActivity.SETTING_DEVICE_NAME, null)
            bluetoothDeviceAddress = settings.getString(SettingsActivity.SETTING_DEVICE_ADDRESS, null)
            gatewayUrl = settings.getString(SettingsActivity.SETTING_DEVICE_HTTP_GATEWAY, null)
            // String dataFormat = settings.getString("dataFormat", "crdt");
            deviceType = settings.getString(SettingsActivity.SETTING_DEVICE_TYPE, "Arduino")
            safeDrivingMode = settings.getBoolean(SettingsActivity.SETTING_SECURITY_SAFE_MODE, true)
            bluetoothBackgroundMode = settings.getBoolean(SettingsActivity.SETTING_DEVICE_USE_BACKGROUND_MODE, false)
            milesMode = settings.getBoolean(SettingsActivity.SETTING_CAR_USE_MILES, false)
            altFieldsMode = settings.getBoolean(SettingsActivity.SETTING_DEVICE_USE_ISOTP_FIELDS, false)
            //dataExportMode = settings.getBoolean(SettingsActivity.SETTING_LOGGING_USE_SD_CARD, false);
            debugLogMode = settings.getBoolean(SettingsActivity.SETTING_LOGGING_DEBUG_LOG, false)
            fieldLogMode = settings.getBoolean(SettingsActivity.SETTING_LOGGING_FIELDS_LOG, false)
            toastLevel = settings.getInt(SettingsActivity.SETTING_DISPLAY_TOAST_LEVEL, TOAST_ELM.toInt())


            val btName = bluetoothDeviceName
            if (btName != null && btName.length > 4) BluetoothManager.instance.isDummyMode =
                btName.substring(0, 4).compareTo("HTTP") == 0

            // Set car model
            car = settings.getInt(SettingsActivity.SETTING_CAR_MODEL, CAR_NONE.toInt())

            // Ph2 and Spring have no altfields
            if (car == CAR_X10PH2.toInt() || car == CAR_SPRING.toInt()) {
                altFieldsMode = false
            }

            // as the settings may have changed, we need to reload different things

            // create a new device
            if (deviceType == null) deviceType = "" // overdone, but keep lint happy

            when (deviceType) {
                "Bob Due", "CanSee" -> device = CanSee()
                "ELM327", "ELM327Wifi", "ELM327Ble", "USB" ->                     // the transport follows from the stored address
                    if (bluetoothDeviceAddress?.startsWith(BleTransport.ADDRESS_PREFIX) == true) {
                        device = ELM327(BleTransport(bluetoothDeviceAddress))
                    } else if (bluetoothDeviceAddress?.startsWith(UsbTransport.ADDRESS_PREFIX) == true) {
                        device = ELM327(UsbTransport(bluetoothDeviceAddress))
                    } else if (deviceType == "ELM327Wifi" || (bluetoothDeviceAddress?.startsWith(WifiTransport.ADDRESS_PREFIX) == true)) {
                        device = ELM327(WifiTransport(bluetoothDeviceAddress))
                    } else {
                        device = ELM327()
                    }

                "ELM327Http", "Http" -> device = Http()
                else -> device = null
            }

            // since the car type may have changed, reload the ecus (ze50 and non ze50), frame timings and fields
            Ecus.instance.load()
            Frames.instance.load()
            fields.load()

            if (device != null) {
                // initialise the connection
                device?.initConnection()

                // register application wide fields
                // registerApplicationFields(); // now done in Fields.load
            }

            // after loading PREFERENCES we may have new values for "debugLogMode"
            debugLogMode = dataLogger!!.activate(debugLogMode)
        } catch (e: Exception) {
            if (BuildConfig.BRANCH == "master") {
                Crashlytics.logException(e)
            } else {
                e.printStackTrace()
            }
        }
    }

    fun registerApplicationFields() {
        var field: Field? = fields.getBySID("5d7.0")
        if (safeDrivingMode) {
            // speed
            if (field != null) {
                field.addListener(getInstance()) // callback is onFieldUpdateEvent
                device?.addApplicationField(field, 10000) // query every 10 seconds
            }
        } else {
            if (field != null) {
                field.removeListener(getInstance())
                device?.removeApplicationField(field)
            }
        }

        // (de)activate the secure gateway
        if (pokeSecureGateway) {
            field = fields.getBySID("18daf1d2.5003.0")
            if (isPh2) {
                if (field != null) {
                    field.addListener(getInstance()) // callback is onFieldUpdateEvent
                    device?.addApplicationField(field, 3000) // keep awake every 3 seconds
                }
            } else {
                if (field != null) {
                    field.removeListener(getInstance())
                    device?.removeApplicationField(field)
                }
            }
        }
    }

    private fun updateActionBar() {
        when (viewPager!!.currentItem) {
            0 -> actionBar?.setIcon(R.mipmap.ic_launcher)
            1 -> actionBar?.setIcon(R.drawable.fragment_technical)
            2 -> actionBar?.setIcon(R.drawable.fragment_experimental)
            else -> {}
        }
    }


    private var viewPager: ViewPager? = null
    private var actionBar: ActionBar? = null

    /**
     * USB and WiFi dongles do not need any Bluetooth permission, so their listener is always set
     */
    private fun configureDirectConnectionListener() {
        setDirectConnectionListener(object : BluetoothEvent {
            override fun onBeforeConnect() {
                showBluetoothState(BLUETOOTH_SEARCH)
            }

            override fun onAfterConnect(bluetoothSocket: BluetoothSocket?) {
                device?.init(visible)
                showBluetoothState(BLUETOOTH_CONNECTED)
            }

            override fun onBeforeDisconnect(bluetoothSocket: BluetoothSocket?) {
            }

            override fun onAfterDisconnect() {
                showBluetoothState(BLUETOOTH_DISCONNECTED)
            }
        })
    }

    private fun configureBluetoothManager() {
        // configure Bluetooth manager
        BluetoothManager.instance.setBluetoothEvent(object : BluetoothEvent {
            override fun onBeforeConnect() {
                showBluetoothState(BLUETOOTH_SEARCH)
            }

            override fun onAfterConnect(bluetoothSocket: BluetoothSocket?) {
                device?.init(visible)
                showBluetoothState(BLUETOOTH_CONNECTED)
            }

            override fun onBeforeDisconnect(bluetoothSocket: BluetoothSocket?) {
            }

            override fun onAfterDisconnect() {
                showBluetoothState(BLUETOOTH_DISCONNECTED)
            }
        })

        // detect hardware status
        val BT_STATE = BluetoothManager.instance.hardwareState
        if (BT_STATE == BluetoothManager.STATE_BLUETOOTH_NOT_AVAILABLE) toast("Sorry, but your device doesn't seem to have Bluetooth support!")
        else if (BT_STATE == BluetoothManager.STATE_BLUETOOTH_NOT_ACTIVE) {
            val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            startActivityForResult(enableBtIntent, 1)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String?>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        when (requestCode) {
            100 -> if (grantResults.size > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED
            ) {
                // toast("BLUETOOTH_CONNECT Granted!");
                configureBluetoothManager()
            } else {
                // toast("BLUETOOTH_CONNECT Denied!");
            }

            101 -> if (grantResults.size > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED
            ) {
                // toast("BLUETOOTH_SCAN Granted!");
                configureBluetoothManager()
            } else {
                // toast("BLUETOOTH_SCAN Denied!");
            }

            102 -> if (grantResults.size > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED
            ) {
                // toast("WRITE_EXTERNAL_STORAGE Granted!");
                storageGranted = true
            } else {
                // toast("WRITE_EXTERNAL_STORAGE Denied!");
                storageGranted = false
            }
        }
    }

    private fun requestPermission(permissionName: String?, permissionRequestCode: Int) {
        ActivityCompat.requestPermissions(
            this,
            arrayOf<String?>(permissionName), permissionRequestCode
        )
    }

    fun checkPermissions() {
        val permissionCheck: Int

        if (Build.VERSION.SDK_INT > 30) {
            // request both at once: a second request while the first dialog is showing is dropped
            // by Android, which left BLUETOOTH_SCAN (or CONNECT) silently ungranted
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf<String>(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN), 100
                )
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Android 11+: files go to Download/CanZE, which needs no permission
            storageGranted = true
        } else {
            permissionCheck = ContextCompat.checkSelfPermission(
                this, Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
            // granted earlier: there is no permission result callback then
            storageGranted = permissionCheck == PackageManager.PERMISSION_GRANTED
            if (!storageGranted) {
                requestPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE, 102)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        configureDirectConnectionListener()
        checkPermissions()

        if ((ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
                    Build.VERSION.SDK_INT > 30)
            ||
            (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED &&
                    Build.VERSION.SDK_INT <= 30)
        ) {
            configureBluetoothManager()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // always create an instance
        instance = this

        // needed to get strings from resources in non-Activity classes
        res = resources

        handleDarkMode()

        // dataLogger = DataLogger.getInstance();
        dataLogger = DataLogger()

        debug("MainActivity: onCreate")

        // Messages from the device layer are toasts on whatever screen is open. MainActivity lives
        // under all other screens, so it collects for its whole lifetime (not only while started).
        lifecycleScope.launch {
            AppMessages.messages.collect { showUserMessage(it) }
        }

        //MainActivity.context = getApplicationContext();
        window.requestFeature(Window.FEATURE_ACTION_BAR)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        SystemUiCompat.applySafeSystemBars(this)

        // navigation bar
        val appSectionsPagerAdapter = AppSectionsPagerAdapter(supportFragmentManager)
        actionBar = supportActionBar
        actionBar?.displayOptions = ActionBar.DISPLAY_SHOW_HOME or ActionBar.DISPLAY_SHOW_TITLE
        //actionBar.setNavigationMode(ActionBar.NAVIGATION_MODE_TABS);
        viewPager = findViewById<ViewPager>(R.id.main)
        viewPager?.setAdapter(appSectionsPagerAdapter)
        // viewPager.setOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
        viewPager?.addOnPageChangeListener(object : SimpleOnPageChangeListener() {
            override fun onPageSelected(position: Int) {
                //actionBar.setSelectedNavigationItem(position);
                updateActionBar()
            }
        })
        updateActionBar()

        /*
        int permission;

        permission= ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT);
        Log.w("canze-bt","BLUETOOTH_CONNECT: "+permission);
        if (permission != PackageManager.PERMISSION_GRANTED){
            Log.w("canze-bt","BLUETOOTH_CONNECT: request!");
            ActivityCompat.requestPermissions(
                    this,
                    new String[] {Manifest.permission.BLUETOOTH_CONNECT},
                    REQ
            );
        }

        permission = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION);
        Log.w("canze-bt","ACCESS_FINE_LOCATION: "+permission);
        Log.w("canze-bt","PERMISSION_GRANTED: "+PackageManager.PERMISSION_GRANTED);
        if (permission != PackageManager.PERMISSION_GRANTED){
            Log.w("canze-bt","ACCESS_FINE_LOCATION: request!");
            ActivityCompat.requestPermissions(
                    this,
                    new String[] {Manifest.permission.ACCESS_FINE_LOCATION},
                    1
            );
        }*/

        // setTitle(TAG + " - not connected");
        showBluetoothState(BLUETOOTH_DISCONNECTED)

        // open the database
        getInstance(baseContext).open()
        // cleanup
        CanzeDataSource.instance?.cleanUp()

        // setup cleaning (once every hour)
        // Extra check for non null CanzeDatasource instance
        val cleanUpRunnable = Runnable {
            val dsInstance = CanzeDataSource.instance
            if (dsInstance != null) {
                dsInstance.cleanUp()
            }
        }
        val handler = Handler()
        handler.postDelayed(cleanUpRunnable, (60 * 1000).toLong())


        // register for bluetooth changes
        val intentFilter = IntentFilter(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        this.registerReceiver(broadcastReceiver, intentFilter)


        // load settings
        // - includes the reader
        // - includes the decoder
        //loadSettings(); --> done in onResume

        // load fields from static code
        debug("Loaded fields: " + fields.size())

        // load fields
        //final SharedPreferences settings = getSharedPreferences(PREFERENCES_FILE, 0);
        (Thread(Runnable {
            debug("Loading fields last field values from database")
            for (i in 0..<fields.size()) {
                val field: Field? = fields.get(i)
                if (field != null) field.setCalculatedValue((CanzeDataSource.instance?.getLast(field.sID) ?: Double.NaN))
                //debug("MainActivity: Setting "+field.getSID()+" = "+field.getValue());
                //f.setValue(settings.getFloat(f.getUniqueID(), 0));
            }
            debug("Loading fields last field values from database (done)")
        })).start()
    }

    fun handleDarkMode() {
        // dark mode handling

        // this is a silly extra check against surious NPEs

        if (instance == null) return

        // this is another check against NPE
        if (instance?.baseContext == null) return

        // due to a few NullPointerExceptions on getSharedPreferences, now explicitely using the application context jm20191223
        val c: Context = instance?.applicationContext ?: return

        val set = c.getSharedPreferences(PREFERENCES_FILE, 0)
        var darkModeSetting: Int
        try { // handle old boolean preference
            darkModeSetting = set.getInt(SettingsActivity.SETTING_DISPLAY_THEME, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        } catch (e: ClassCastException) {
            darkModeSetting = if (set.getBoolean(SettingsActivity.SETTING_DISPLAY_THEME, false)) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }

        if (AppCompatDelegate.getDefaultNightMode() != darkModeSetting) { // 2
            AppCompatDelegate.setDefaultNightMode(darkModeSetting)
            if (Build.VERSION.SDK_INT < 28) {
                finish()
                startActivity(Intent(this@MainActivity, this@MainActivity.javaClass))
            }
        }
    }

    private var displayDone = false

    public override fun onResume() {
        debug("MainActivity: onResume")
        setBluetoothMenuItem(mOptionsMenu)

        instance = this // If I am not mistaken, instance should only ever be populated in onCreate

        visible = true
        super.onResume()

        // if returning from a single widget activity, we have to leave here!
        if (returnFromWidget) {
            returnFromWidget = false
            return
        }

        // remove progress spinners
        runOnUiThread(Runnable {
            var pb: ProgressBar?
            pb = findViewById<ProgressBar?>(R.id.progressBar_cyclic0)
            if (pb != null) pb.visibility = View.GONE
            pb = findViewById<ProgressBar?>(R.id.progressBar_cyclic1)
            if (pb != null) pb.visibility = View.GONE
            pb = findViewById<ProgressBar?>(R.id.progressBar_cyclic2)
            if (pb != null) pb.visibility = View.GONE
        })

        // load/reload settings if they have not been loaded yet
        if (null == this.settings) {
            this.loadSettings()
        }

        if (!leaveBluetoothOn) {
            showBluetoothState(BLUETOOTH_DISCONNECTED)
            (Thread(Runnable { this.reloadBluetooth() })).start()
        }

        if (!displayDone) if (!this.settings.getBoolean(SettingsActivity.SETTING_APP_DISCLAIMER_SEEN, false)) {
            val alertDialogBuilder = AlertDialog.Builder(this)
            displayDone = true

            // set title
            alertDialogBuilder.setTitle(string.prompt_Disclaimer)

            // set dialog message
            var yes: String = getStringSingle(string.prompt_Accept)
            var no: String = getStringSingle(string.prompt_Decline)

            val display = windowManager.defaultDisplay
            val size = Point()
            display.getSize(size)
            var width = size.x.toFloat()
            var height = size.y.toFloat()
            // int height = size.y;
            width = width / resources.displayMetrics.scaledDensity
            height = height / resources.displayMetrics.scaledDensity
            if (width <= 480 || height <= 480) {
                yes = getStringSingle(string.default_Yes)
                no = getStringSingle(string.default_No)
            }

            alertDialogBuilder
                .setMessage(Html.fromHtml(getStringSingle(string.prompt_DisclaimerText)))
                .setCancelable(true)
                .setPositiveButton(yes, DialogInterface.OnClickListener { dialog: DialogInterface?, id: Int ->
                    // if this button is clicked, close
                    val editor = settings.edit()
                    editor.putBoolean(SettingsActivity.SETTING_APP_DISCLAIMER_SEEN, true)
                    // editor.commit();
                    editor.apply()
                    // current activity
                    dialog?.cancel()
                })
                .setNegativeButton(
                    no,
                    DialogInterface.OnClickListener { dialog: DialogInterface?, id: Int ->
                        // if this button is clicked, just close
                        // the dialog box and do nothing
                        dialog?.cancel()
                        //MainActivity.this.finishAffinity(); requires API16
                        this@MainActivity.finish()
                        Process.killProcess(Process.myPid())
                        System.exit(0)
                    })

            // create alert dialog
            val alertDialog = alertDialogBuilder.create()

            // show it
            alertDialog.show()
            //alertDialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextSize(TypedValue.COMPLEX_UNIT_SP, 25.0f);
            //alertDialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextSize(TypedValue.COMPLEX_UNIT_SP, 25.0f);
        }

        // do we need to start another default activity (but leave main in the stack)?
        // first, we select the proper fragment. Note that this is a precursor to running another
        // activity. -1 means no change, 0 means you might actually also select an activity even
        // if it is on the 0th fragment.
        if (startAnotherFragmentIndex == -2) {
            startAnotherFragmentIndex = settings.getInt(SettingsActivity.SETTING_DISPLAY_STARTUP_MENU, -1)
        }
        //debug("LOADING: "+startAnotherFragmentIndex);
        var startAnotherActivityIndex = -1
        try { // try as in a test version this was a string
            startAnotherActivityIndex = settings.getInt(SettingsActivity.SETTING_DISPLAY_STARTUP_ACTIVITY, -1)
        } catch (e: Exception) {
            // do nothing
        }
        if (startAnotherFragmentIndex >= 0) {
            // switch to the proper fragment
            viewPager?.setCurrentItem(startAnotherFragmentIndex)
            // ensure it won't happen again i.e. after Settings or dark mode change
            // note that putting this code in onCreate is not the best idea as i.e. the fields have
            // not been read in yet
            startAnotherFragmentIndex = -1
            // if also another activity is to be started
            val a = ActivityRegistry.instance.getById(startAnotherActivityIndex)
            if (a != null) {
                try {
                    // get it's class and start it
                    val intent = Intent(this, a.classOf)
                    leaveBluetoothOn = true
                    this.startActivityForResult(intent, LEAVE_BLUETOOTH_ON)
                    // do NOT finish this activity so the main stack is intact
                } catch (e: Exception) {
                    // do nothing if starting another activity fails, so stay on MainActivity
                }
            }
        }
    }

    private fun reloadBluetooth() {
        reloadBluetooth(true)
    }

    fun reloadBluetooth(reloadSettings: Boolean) {
        if (reloadSettings) {
            // re-load the settings. It will do a device.initConnection (start poller if there is a connection)
            loadSettings()
        } else {
            // else only (re)initialize the connection
            if (device != null) {
                device?.initConnection()
            }
        }

        // USB and WiFi devices connect themselves (blocking, so not on the UI thread)
        if (device?.usesBluetoothManager() == false) {
            debug("MainActivity.reloadBluetooth: direct (USB / WiFi) device selected, connecting")
            val directDevice: Device? = device
            Thread(Runnable {
                if (directDevice?.connect() != true) {
                    toast(string.message_CantConnect)
                }
            }).start()
            return
        }

        // try to get a new BT thread
        BluetoothManager.instance.connect(
            bluetoothDeviceAddress,
            !(altFieldsMode && device is ELM327),  // go insecure if ELM and in altFieldsmode
            BluetoothManager.RETRIES_INFINITE
        )
    }

    public override fun onPause() {
        debug("MainActivity.onPause")
        debug("MainActivity.onPause > leaveBluetoothOn = " + leaveBluetoothOn)
        visible = false

        // stop here if BT should stay on! (also while Android Auto shows CanZE: the phone is
        // usually locked then)
        if (bluetoothBackgroundMode || isActive) {
            super.onPause()
            return
        }

        if (!leaveBluetoothOn) {
            device?.clearFields()
            debug("MainActivity.onPause: stopping BT")
            stopBluetooth()
        }

        super.onPause()
    }

    private fun stopBluetooth() {
        stopBluetooth(true)
    }

    fun stopBluetooth(reset: Boolean) {
        if (device != null) {
            // stop the device
            debug("MainActivity.stopBluetooth > stopAndJoin")
            device?.stopAndJoin()
            // remove reference
            if (reset) {
                device?.clearFields()
            }
        }

        // USB and WiFi devices manage their own connection
        if (device?.usesBluetoothManager() == false) {
            debug("MainActivity.stopBluetooth: disconnecting direct (USB / WiFi) device")
            device?.disconnect()
            return
        }

        // disconnect BT
        debug("MainActivity.stopBluetooth > BT disconnect")
        BluetoothManager.instance.disconnect()
    }

    public override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        debug("MainActivity.onActivityResult")
        debug("MainActivity.onActivityResult > requestCode = " + requestCode)
        debug("MainActivity.onActivityResult > resultCode = " + resultCode)

        // this must be set in any case
        leaveBluetoothOn = false

        if (requestCode == SETTINGS_ACTIVITY) {
            // load settings
            loadSettings()
        } else if (requestCode == LEAVE_BLUETOOTH_ON) {
            debug("MainActivity.onActivityResult > " + LEAVE_BLUETOOTH_ON)
            returnFromWidget = true
            // register fields this activity needs
            /*
            registerFields();
             */
        } else super.onActivityResult(requestCode, resultCode, data)
    }

    override fun onDestroy() {
        debug("MainActivity: onDestroy")

        dataLogger?.destroy() // clean up

        if (device != null) {
            // stop the device nicely
            device?.stopAndJoin()
            device?.clearFields()
            // USB / WiFi are not disconnected by stopAndJoin
            if (device?.usesBluetoothManager() == false) device?.disconnect()
        }
        // disconnect the bluetooth
        BluetoothManager.instance.disconnect()

        // un-register for bluetooth changes
        this.unregisterReceiver(broadcastReceiver)

        super.onDestroy()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        mOptionsMenu = menu
        // Inflate the menu; this adds items to the action bar if it is present.
        menuInflater.inflate(R.menu.menu_main, menu)
        mBtState = BLUETOOTH_DISCONNECTED

        // Only enable the force crash option when we're in the debug variant
        // Note that beta builds supposed to always be build through the
        // release variant. The safes way to do this is through the command line
        // using ./gradlew bundleRelease
        //if (BuildConfig.BUILD_TYPE.equals("debug")) setForceCrash(menu);
        if (BuildConfig.DEBUG) setForceCrash(menu)

        // Demo for Android auto, when we don't have real data from vehicle.
        if (BuildConfig.DEBUG) setDemoAa(menu)

        // get a reference to the bluetooth action button
        setBluetoothMenuItem(menu) //bluetoothMenutItem = menu.findItem(R.id.action_bluetooth);


        // and put the right view on it
        // bluetoothMenutItem.setActionView(R.layout.animated_menu_item);

        // set the correct initial state moved upm as setluetoothMenuItem sets it
        // showBluetoothState(BLUETOOTH_DISCONNECTED);


        // get access to the image view ==> moved to setBluetoothMenuItem
        /*        ImageView imageView = bluetoothMenutItem.getActionView().findViewById(R.id.animated_menu_item_action);
        // define an action
        imageView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                (new Thread(new Runnable() {
                    @Override
                    public void run() {
                        toast(getStringSingle(R.string.toast_Reconnecting));
                        stopBluetooth();
                        reloadBluetooth();
                    }
                })).start();
            }
        });
*/
        return true
    }

    private fun setForceCrash(menu: Menu?) {
        if (menu == null) return
        val crasher = menu.findItem(R.id.action_crash)
        crasher.isVisible = true
    }

    private fun setDemoAa(menu: Menu?) {
        if (menu == null) return
        val crasher = menu.findItem(R.id.action_aa_demo)
        crasher.isVisible = true
    }


    fun setBluetoothMenuItem(menu: Menu?) {
        if (menu == null) return
        bluetoothMenutItem = menu.findItem(R.id.action_bluetooth)
        showBluetoothState(mBtState)
        // get access to the image view
        val imageView = bluetoothMenutItem?.actionView?.findViewById<ImageView>(R.id.animated_menu_item_action) ?: return
        // define an action
        imageView.setOnClickListener(View.OnClickListener { v: View? ->
            (Thread(object : Runnable {
                override fun run() {
                    // Ensure device is initialized
                    if (device == null) {
                        debug("MainActivity: Device is null, loading settings first")
                        loadSettings()
                    }

                    // USB / WiFi: toggle the connection
                    val directDevice = device
                    if (directDevice != null && !directDevice.usesBluetoothManager()) {
                        if (directDevice.isConnected) {
                            debug("MainActivity: direct device is connected, disconnecting...")
                            toast("Disconnecting...")
                            stopBluetooth(false) // This will call disconnect via event
                        } else {
                            debug("MainActivity: direct device is disconnected, connecting...")
                            toast(getStringSingle(string.toast_Reconnecting))
                            stopBluetooth(false) // Stop any previous state

                            // a successful connect fires onAfterConnect, which starts the poller
                            if (!directDevice.connect()) {
                                toast(string.message_CantConnect)
                            }
                        }
                    } else {
                        // Bluetooth - use original behavior (reconnect)
                        toast(getStringSingle(string.toast_Reconnecting))
                        stopBluetooth(false) // do NOT clear the activity queue
                        reloadBluetooth(false) // no need to reload settings
                    }
                }
            })).start()
        })
    }

    private fun showBluetoothState(btState: Int) {
        mBtState = btState // save state. The icon must be redrawn in the last state if activity switches
        if (bluetoothMenutItem != null) {
            val view = bluetoothMenutItem?.actionView ?: return
            val imageView = view.findViewById<ImageView>(R.id.animated_menu_item_action)

            runOnUiThread(Runnable {
                // stop the animation if there is one running
                var frameAnimation: AnimationDrawable? = null
                if (imageView.background is AnimationDrawable) {
                    frameAnimation = imageView.background as AnimationDrawable?
                    if (frameAnimation?.isRunning == true) frameAnimation.stop()
                }
                when (btState) {
                    BLUETOOTH_DISCONNECTED -> imageView.setBackgroundResource(R.drawable.bluetooth_none) // 21, white icon
                    BLUETOOTH_CONNECTED -> imageView.setBackgroundResource(R.drawable.bluetooth_3) // 23, blue icon
                    BLUETOOTH_SEARCH -> {
                        imageView.setBackgroundResource(R.drawable.animation_bluetooth) // 22, animated blue icon
                        // AnimationDrawable frameAnimation = (AnimationDrawable) imageView.getBackground();
                        if (frameAnimation != null) frameAnimation.start()
                    }

                    else -> {}
                }
            })
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        val id = item.itemId

        // start the settings activity
        if (id == R.id.action_settings) {
            if (isSafe) {
                // run a toast
                // toast(R.string.toast_WaitingSettings);

                // display the spinner

                runOnUiThread(Runnable {
                    var pb: ProgressBar? = null
                    if (viewPager!!.currentItem == 0) {
                        pb = findViewById<ProgressBar?>(R.id.progressBar_cyclic0)
                    } else if (viewPager!!.currentItem == 1) {
                        pb = findViewById<ProgressBar?>(R.id.progressBar_cyclic1)
                    } else if (viewPager!!.currentItem == 2) {
                        pb = findViewById<ProgressBar?>(R.id.progressBar_cyclic2)
                    }
                    if (pb != null) pb.visibility = View.VISIBLE
                })

                (Thread(Runnable {
                    if (device != null) {
                        // stop the BT device
                        device?.stopAndJoin()
                        device?.clearFields()
                        // USB / WiFi are not disconnected by stopAndJoin
                        if (device?.usesBluetoothManager() == false) device?.disconnect()
                        BluetoothManager.instance.disconnect()
                    }
                    // load the activity
                    checkPermissions()
                    if ((ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED &&
                                Build.VERSION.SDK_INT > 30)
                        ||
                        (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH) != PackageManager.PERMISSION_GRANTED &&
                                Build.VERSION.SDK_INT <= 30)
                    ) {
                        toast("Can't open settings without having the permission to use bluetooth. Sorry!")
                    } else {
                        val intent = Intent(this@MainActivity, SettingsActivity::class.java)
                        startActivityForResult(intent, SETTINGS_ACTIVITY)
                    }
                })).start()
                return true
            }

            // see AppSectionsPagerAdapter for the right sequence
        } else if (id == R.id.action_main) {
            viewPager?.setCurrentItem(0, true)
            updateActionBar()
        } else if (id == R.id.action_technical) {
            viewPager?.setCurrentItem(1, true)
            updateActionBar()
        } else if (id == R.id.action_experimental) {
            viewPager?.setCurrentItem(2, true)
            updateActionBar()
        } else if (id == R.id.action_crash) {
            val alertDialog = AlertDialog.Builder(this).create()
            alertDialog.setButton(
                AlertDialog.BUTTON_POSITIVE, "Force Crash",
                DialogInterface.OnClickListener { dialog: DialogInterface?, which: Int ->
                    throw RuntimeException("Test crash")
                })
            alertDialog.show()

            val btnPositive = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE) // get the button
            val layoutParams = btnPositive.layoutParams as LinearLayout.LayoutParams // get its layout
            layoutParams.width = ViewGroup.LayoutParams.MATCH_PARENT // adjust it
            btnPositive.layoutParams = layoutParams // apply it
        } else if (id == R.id.action_custom) {
            viewPager?.setCurrentItem(3, true)
            updateActionBar()
        } else if (id == R.id.action_aa_demo) {
            // Demo is only available when no real device address is configured.
            // fields is always non-null (singleton), so we check device + address only.
            val addr: String? = getBluetoothDeviceAddress()
            val isConfigured = device != null && addr != null && !addr.isEmpty()
            if (isConfigured) {
                Toast.makeText(this, string.aa_demo_unavailable, Toast.LENGTH_SHORT).show()
            } else {
                val nowActive = AaDemoManager.instance.toggleDemo()
                Toast.makeText(
                    this,
                    if (nowActive) string.aa_demo_started else string.aa_demo_stopped,
                    Toast.LENGTH_SHORT
                ).show()
                val demoItem = mOptionsMenu?.findItem(R.id.action_aa_demo)
                if (demoItem != null) {
                    demoItem.setTitle(if (nowActive) string.menu_aa_demo_stop else string.menu_aa_demo)
                }
            }
        }


        return super.onOptionsItemSelected(item)
    }

    override fun onFieldUpdateEvent(field: Field) {
        if (field.sID == "5d7.0") {
            //debug("Speed "+field.getValue());
            isDriving = (field.getValue() > 10)
        }
    }

    private fun versionChangeCheck(settings: SharedPreferences) {
        // get the current and the saved version of the app
        var previousVersion: String = settings.getString(SettingsActivity.SETTING_APP_VERSION, "") ?: ""
        var currentVersion: String? = ""
        try {
            val pInfo = packageManager.getPackageInfo(packageName, 0)
            currentVersion = pInfo.versionName
        } catch (e: Exception) {
            // ignore this error, currentVersion = ""
        }

        if (currentVersion == previousVersion) return

        // this case statement contains optional code to move a previous instance of the app to the
        // current state
        if (previousVersion == null) previousVersion = "" // keep lint happy

        when (previousVersion) {
            "" ->                 // clear database
                CanzeDataSource.instance?.clear()

            else ->
                CanzeDataSource.instance?.clear()
        }

        // if we successfully got the current version of the app, we save it in the preferences
        if (currentVersion != "") {
            val editor = settings.edit()
            editor.putString(SettingsActivity.SETTING_APP_VERSION, currentVersion)
            editor.apply()
            // finish(); // unclear why I put this here. I see no need to finish the app after a conversion, and finishing in a thread is a pretty bad idea anyway.
        }
    }


    // same display and level filter ("toast level" setting) as the former MainActivity.toast calls
    private fun showUserMessage(message: UserMessage) {
        when (message) {
            is UserMessage.Text -> toast(message.level.value, message.text)
            is UserMessage.Resource -> toast(message.level.value, message.resId)
        }
    }

    fun setDebugListener(debugListener: DebugListener?) {
        this.debugListener = debugListener
    }

    fun dropDebugMessage(msg: String?) {
        debugListener?.dropDebugMessage(msg)
    }

    fun appendDebugMessage(msg: String?) {
        debugListener?.appendDebugMessage(msg)
    }

    // Java: getScreenOrientation(). A function, so it cannot be mixed up with the cached
    // companion value screenOrientation used by isLandscape / isPortrait.
    private fun readScreenOrientation(): Int {
        val wm = windowManager ?: return Configuration.ORIENTATION_PORTRAIT
        val display = wm.defaultDisplay ?: return Configuration.ORIENTATION_PORTRAIT

        val point = Point()
        display.getSize(point)
        if (point.x > point.y) {
            return Configuration.ORIENTATION_LANDSCAPE
        }
        return Configuration.ORIENTATION_PORTRAIT
    }

    val isLandscape: Boolean
        get() {
            if (screenOrientation == 0) screenOrientation = readScreenOrientation()
            return screenOrientation == Configuration.ORIENTATION_LANDSCAPE
        }

    val isPortrait: Boolean
        get() {
            if (screenOrientation == 0) screenOrientation = readScreenOrientation()
            return screenOrientation == Configuration.ORIENTATION_PORTRAIT
        }

    val isExternalStorageWritable: Boolean
        get() {
            if (!storageGranted) return false
            val SDstate = Environment.getExternalStorageState()
            return (Environment.MEDIA_MOUNTED == SDstate)
        }

    val externalFolder: String
        get() {
            // old code path
            // return Environment.getExternalStorageDirectory().getAbsolutePath() + "/CanZE/";

            // moved to new data storage framework starting Android 10
            // On a Samsung J6 this returns /storage/emulated/0/Android/data/lu.fisch.canze/files/
            // In the My Files app this is visible under Internal Storage > Android > data > lu.fisch.canze > files
            // In a connected Ubuntu PC this shows up as Samsung Android > Phone > Android > data > lu.fisch.canze > files
            // Two isues
            // - through USB the folder is unfortunately read-only. This makes it almost impossible to use the _Research facility
            // - it selects Internal storage instead of SD card. Why is somewhat unclear, but more or less OK for now
            //Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            //startActivityForResult(intent, 713);

            // Android 11+ (scoped storage) does not allow new folders in the storage root, but an
            // app may write its own files to Download without any permission

            val path = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "CanZE")
            else
                Environment.getExternalStoragePublicDirectory("CanZE")
            //debug("Datalogger: "+Environment.DIRECTORY_DCIM);
            path.mkdirs()
            return path.absolutePath + "/"

            //return getExternalFilesDir(null).getAbsolutePath() + "/";
        }

    companion object {
        const val TAG: String = "CanZE"

        // Runs when the class is loaded, before any instance: some fields log while they are
        // created (before onCreate). Moves to CanZeApplication with the AppContainer (task 2.4).
        init {
            AppLog.init(AndroidLogger())
        }

        // SPP UUID service
        // private static final UUID MY_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
        const val PREFERENCES_FILE: String = "lu.fisch.canze.settings"
        const val DATA_FILE: String = "lu.fisch.canze.data"

        const val pokeSecureGateway: Boolean = false

        // MAC-address of Bluetooth module (you must edit this line)
        private var bluetoothDeviceAddress: String? = null
        private var bluetoothDeviceName: String? = null

        // url of gateway if in use
        private var gatewayUrl: String? = null

        // public final static int RECEIVE_MESSAGE      = 1;
        const val REQUEST_ENABLE_BT: Int = 3
        const val SETTINGS_ACTIVITY: Int = 7
        const val LEAVE_BLUETOOTH_ON: Int = 11

        // note that the CAR constants are stored in the option property of the field object
        // this is a short
        // public static final short CAR_MASK            = 0xff;
        const val CAR_NONE: Short = 0x000

        //public static final int CAR_ANY               = 0x0ff;
        const val CAR_TWINGO: Short = 0x001
        const val CAR_ZOE_Q210: Short = 0x002

        //public static final short CAR_KANGOO = 0x004;
        const val CAR_TWIZY: Short = 0x008
        const val CAR_X10PH2: Short = 0x010 // ZE50
        const val CAR_ZOE_R240: Short = 0x020
        const val CAR_ZOE_Q90: Short = 0x040
        const val CAR_ZOE_R90: Short = 0x080

        // Dacia Spring has its own asset folder whose fields are flagged ff/1ff/2ff/4ff, so the
        // bit overlap with CAR_X10PH2 | CAR_ZOE_R240 does not matter. Same value as CanZE+ uses.
        const val CAR_SPRING: Short = 0x030

        const val FIELD_TYPE_MASK: Short = 0x700

        //public static final short FIELD_TYPE_UNSIGNED = 0x000;
        const val FIELD_TYPE_SIGNED: Short = 0x100
        const val FIELD_TYPE_STRING: Short = 0x200
        const val FIELD_TYPE_HEXSTRING: Short = 0x400
        const val FIELD_SELFPROPELLED: Short = 0x800

        // Menus
        const val MENU_MAIN: Int = 0
        const val MENU_TECHNICAL: Int = 1
        const val MENU_EXPERIMENTAL: Int = 2
        const val MENU_CUSTOM: Int = 3

        const val reduction: Double = 9.32 // update suggested by Loc Dao

        var screenOrientation: Int = 0

        val fields: Fields = Fields.instance

        var device: Device? = null

        private var instance: MainActivity? = null

        //private static Context context = null;
        var safeDrivingMode: Boolean = true
        var bluetoothBackgroundMode: Boolean = false
        var debugLogMode: Boolean = false
        var fieldLogMode: Boolean = false

        // use "debugLogMode" instead
        //public static boolean dataExportMode = false;
        var dataLogger: DataLogger? = null // rather use singleton in onCreate

        @JvmField
        var car: Int = CAR_NONE.toInt()
        private var isDriving = false
        var milesMode: Boolean = false
        var altFieldsMode: Boolean = false
        var deviceType: String? = null // Type of device: ELM327, USB, Http, CanSee

        const val storageIsAvailable: Boolean = true
        const val TOAST_NONE: Short = 0
        const val TOAST_ELM: Short = 1
        const val TOAST_ELMCAR: Short = 2
        var toastLevel: Int = TOAST_NONE.toInt() // The lower toastlevel is set, the less messages come through

        // private Fragment actualFragment;
        private var res: Resources? = null
        private const val BLUETOOTH_DISCONNECTED = 21
        private const val BLUETOOTH_SEARCH = 22
        private const val BLUETOOTH_CONNECTED = 23
        fun getInstance(): MainActivity {
            if (instance == null)  /*  TODO I wonder if this is safe beavior. instance should never be null and if it is,
                something is pretty wrong and it is probably not a good plan to create a new object,
                unless I am missing something

                Bob: You are right: in this case instance should never be null! The beneath code
                     is nothing less or more than the singleton-design-pattern.
             */
                instance = MainActivity()
            return instance!!
        }

        @Deprecated(
            "Inject a Logger (lu.fisch.canze.domain.logging) or use AppLog until it can be injected",
            ReplaceWith("AppLog.d(text)", "lu.fisch.canze.domain.logging.AppLog"),
        )
        fun debug(text: String?) {
            AppLog.d(text)
        }

        // ***** Toasts *******
        // message is non-null on purpose: with String? Kotlin would resolve toast(level, text) to the
        // vararg format overload below, which then calls itself (StackOverflowError)
        fun toast(level: Int, message: String) {
            // the lower the level is set, the higer the prio by convension. TOAST_NONE is the highest prio possible
            if (level > toastLevel) return
            if (instance?.isFinishing == false) {
                instance?.runOnUiThread(object : Runnable {
                    override fun run() {
                        try {
                            val c: Context? = instance!!.applicationContext
                            if (c != null) {
                                ToastCompat.makeText(c, message, Toast.LENGTH_SHORT).show()
                            }
                        } catch (e: NullPointerException) {
                            // do nothing. getApplicationContext sometimes trips on a null pointer
                            // exception and when that happens, it's accepable to simply give up
                            // on a transient toast message. An alternative approach might be to use
                            // https://www.dev2qa.com/android-get-application-context-from-anywhere-example/
                            // but it seems that overwriting Application is frowned upon a bit.
                        }
                    }
                })
            }
        }

        private fun toast(message: String) {
            toast(TOAST_NONE.toInt(), message)
        }

        fun toast(level: Int, format: String, vararg arguments: Any?) {
            val finalMessage = String.format(Locale.getDefault(), format, *arguments)
            toast(level, finalMessage)
        }

        private fun toast(format: String, vararg arguments: Any?) {
            toast(TOAST_NONE.toInt(), format, *arguments)
        }

        fun toast(level: Int, resource: Int) {
            val finalMessage: String = getStringSingle(resource)
            toast(level, finalMessage)
        }

        private fun toast(resource: Int) {
            toast(TOAST_NONE.toInt(), resource)
        }

        private const val MY_PERMISSIONS_REQUEST = 123

        val isSafe: Boolean
            get() {
                val safe = !isDriving || !safeDrivingMode
                if (!safe) {
                    Toast.makeText(instance, string.toast_NotWhileDriving, Toast.LENGTH_LONG).show()
                }
                return safe
            }

        val isZOE: Boolean
            get() = (car == CAR_ZOE_Q90.toInt() || car == CAR_ZOE_Q210.toInt() || car == CAR_ZOE_R90.toInt() || car == CAR_ZOE_R240.toInt())


        val isPh2: Boolean
            get() = (car == CAR_X10PH2.toInt())

        @JvmStatic
        val isSpring: Boolean
            get() = (car == CAR_SPRING.toInt())

        val isTwingo: Boolean
            get() = (car == CAR_TWINGO.toInt())

        val isTwizy: Boolean
            get() = (car == CAR_TWIZY.toInt())

        @JvmStatic
        val assetPrefix: String
            get() {
                if (isPh2) return "ZOE_Ph2/"
                if (isTwingo) return "Twingo_3_Ph2/"
                if (isTwizy) return "Twizy/"
                if (isSpring) return "Spring/"
                return "ZOE/"
            }


        //public static boolean isFluKan() {
        //    return (car == CAR_FLUENCE || car == CAR_KANGOO);
        //}
        //public static boolean isTwizy() {
        //    return (car == CAR_TWIZY);
        //}
        fun getBluetoothDeviceAddress(): String? {
            if ("HTTP Gateway" == bluetoothDeviceName) return gatewayUrl
            return bluetoothDeviceAddress
        }

        fun getStringSingle(resId: Int): String {
            if (res == null) return ""
            try {
                return res?.getString(resId) ?: ""
            } catch (e: NotFoundException) {
                return ""
            }
        }

        fun getStringList(resId: Int): Array<String?>? {
            if (res == null) return null
            try {
                return res?.getStringArray(resId)
            } catch (e: NotFoundException) {
                return null
            }
        }
    }
}
