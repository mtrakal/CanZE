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
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.Resources.NotFoundException
import android.graphics.Point
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Html
import android.view.Menu
import android.view.MenuItem
import android.widget.ArrayAdapter
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreference
import com.hoho.android.usbserial.driver.UsbSerialProber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.R
import lu.fisch.canze.R.string
import lu.fisch.canze.actors.Utils.Companion.capitalizeString
import lu.fisch.canze.actors.Utils.Companion.getResId
import lu.fisch.canze.classes.ActivityRegistry
import lu.fisch.canze.classes.Crashlytics
import lu.fisch.canze.database.CanzeDataSource
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.devices.transport.BleTransport
import lu.fisch.canze.devices.transport.WifiTransport

class SettingsActivity : AppCompatActivity() {
    var settingsFragment: SettingsFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        this.settingsFragment = SettingsFragment()
        setContentView(R.layout.activity_settings)
        SystemUiCompat.applySafeSystemBars(this)
        if (savedInstanceState == null) {
            supportFragmentManager
                .beginTransaction()
                .replace(R.id.settings_list_main, settingsFragment!!)
                .commit()
        }
        val actionBar = supportActionBar
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(true)
        }
        // targetSdk 36 does not call onBackPressed (predictive back): save on the back gesture here
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    settingsFragment?.saveSettings()
                    MainActivity.getInstance().handleDarkMode()
                    finish()
                }
            },
        )
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        // Inflate the menu; this adds items to the action bar if it is present.
        menuInflater.inflate(R.menu.menu_settings, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        val id = item.itemId

        if (id == android.R.id.home) {
            settingsFragment?.saveSettings()
            MainActivity.getInstance().handleDarkMode()
            finish()
            return true
        } else if (id == R.id.action_cancel) {
            finish()
            return true
        }

        return super.onOptionsItemSelected(item)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == MainActivity.REQUEST_ENABLE_BT) {
            // Refresh device list for Bluetooth
            settingsFragment?.fillDeviceList()
        }

        MainActivity.debug("Code = " + requestCode)
    }

    class SettingsFragment : PreferenceFragmentCompat() {
        // Settings object
        lateinit var settings: SharedPreferences

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            // Load preferences file
            val preferenceManager = getPreferenceManager()
            preferenceManager.setSharedPreferencesName(MainActivity.PREFERENCES_FILE)
            preferenceManager.setSharedPreferencesMode(0)
            this.settings = preferenceManager.getSharedPreferences()
                ?: requireContext().getSharedPreferences(MainActivity.PREFERENCES_FILE, 0)
            MainActivity.debug(this.settings.toString())

            // Check for non-migrated settings (from old settings version)
            if (!this.settings.getBoolean(SETTING_APP_OLD_SETTINGS_MIGRATED, false)) {
                convertOldSettings(settings)
            }

            // Load views from settings fragment
            setPreferencesFromResource(R.xml.fragment_settings_main, rootKey)

            MainActivity.debug("ALL SETTINGS " + this.settings.all.toString())

            // Bind settings fields events
            bindSettingsEvents()

            // Bind buttons and actions
            bindActionButtons()

            // Load settings
            loadDeviceSettings()
            loadCarSettings()
            loadSecuritySettings()
            loadDisplaySettings()
            loadInfo()
        }

        /*
                @Override
                public void onDetach() {
                    super.onDetach();
                    // saveSettings();
                }
         */
        private fun bindSettingsEvents() {
            // On BT device choice
            findPreference<Preference>(SETTING_DEVICE_CHOICE)?.onPreferenceChangeListener = object : Preference.OnPreferenceChangeListener {
                override fun onPreferenceChange(preference: Preference, newValue: Any): Boolean {
                    val devicesList = preference as ListPreference
                    val choiceValue = newValue.toString()
                    if (DEVICE_VALUE_PAIR_NEW == choiceValue) {
                        // pairing is done in the Android Bluetooth settings. The list is
                        // refreshed when the settings are opened again
                        startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        return false
                    }
                    if (DEVICE_VALUE_SCAN_BLE == choiceValue) {
                        // BLE dongles are not paired, they are found by a scan
                        startBleScan()
                        return false
                    }
                    val choiceLabel = devicesList.entries[devicesList.findIndexOfValue(choiceValue)].toString()

                    applyDeviceSettings(choiceLabel, choiceValue, true) // true = user selection

                    return true
                }
            }

            // On safe mode check
            findPreference<Preference>(SETTING_SECURITY_SAFE_MODE)?.onPreferenceChangeListener = object : Preference.OnPreferenceChangeListener {
                override fun onPreferenceChange(preference: Preference, newValue: Any): Boolean {
                    MainActivity.debug("SAFE MODE VALUE CHANGED" + newValue)
                    return true
                }
            }
            findPreference<Preference>(SETTING_SECURITY_SAFE_MODE)?.onPreferenceClickListener = object : Preference.OnPreferenceClickListener {
                override fun onPreferenceClick(preference: Preference): Boolean {
                    if (!(preference as SwitchPreference).isChecked) {
                        // set dialog message
                        var yes: String = MainActivity.getStringSingle(string.prompt_YesIKnow)
                        var no: String = MainActivity.getStringSingle(string.prompt_NoSecureWay)

                        val display = requireActivity().windowManager.defaultDisplay
                        val size = Point()
                        display.getSize(size)
                        var width = size.x.toFloat()
                        // int height = size.y;
                        width = width / resources.displayMetrics.density * resources.displayMetrics.scaledDensity
                        if (width <= 480) {
                            yes = MainActivity.getStringSingle(string.default_Yes)
                            no = MainActivity.getStringSingle(string.default_No)
                        }

                        val context: Context? = activity
                        val alertDialogBuilder = AlertDialog.Builder(context)

                        // set title
                        alertDialogBuilder.setTitle(string.prompt_Attention)

                        // set dialog message
                        alertDialogBuilder
                            .setMessage(MainActivity.getStringSingle(string.prompt_WarningDriving))
                            .setCancelable(true)
                            .setPositiveButton(
                                yes,
                                object : DialogInterface.OnClickListener {
                                    override fun onClick(dialog: DialogInterface, id: Int) {
                                        // if this button is clicked, close
                                        // current activity
                                        setSwitchPreferenceStatus(preference, SETTING_SECURITY_SAFE_MODE, false)
                                        dialog.cancel()
                                    }
                                },
                            )
                            .setNegativeButton(
                                no,
                                object : DialogInterface.OnClickListener {
                                    override fun onClick(dialog: DialogInterface, id: Int) {
                                        // if this button is clicked, just close
                                        // the dialog box and do nothing
                                        setSwitchPreferenceStatus(preference, SETTING_SECURITY_SAFE_MODE, true)
                                        dialog.cancel()
                                    }
                                },
                            )

                        // create alert dialog
                        val alertDialog = alertDialogBuilder.create()

                        // show it
                        alertDialog.show()

                        // Block the click by default as the actual result is handled by the dialog
                        return false
                    }

                    return true
                }
            }

            // On BT background mode check
            findPreference<Preference>(SETTING_DEVICE_USE_BACKGROUND_MODE)?.onPreferenceClickListener = object : Preference.OnPreferenceClickListener {
                override fun onPreferenceClick(preference: Preference): Boolean {
                    if ((preference as SwitchPreference).isChecked) {
                        // set dialog message
                        var yes: String = MainActivity.getStringSingle(string.prompt_YesIKnow)
                        var no: String = MainActivity.getStringSingle(string.prompt_NoThanks)

                        val display = requireActivity().windowManager.defaultDisplay
                        val size = Point()
                        display.getSize(size)
                        var width = size.x.toFloat()
                        // int height = size.y;
                        width = width / resources.displayMetrics.scaledDensity
                        if (width <= 480) {
                            yes = MainActivity.getStringSingle(string.default_Yes)
                            no = MainActivity.getStringSingle(string.default_No)
                        }

                        val context: Context? = activity
                        val alertDialogBuilder = AlertDialog.Builder(context)

                        // set title
                        alertDialogBuilder.setTitle("ATTENTION")

                        // set dialog message
                        alertDialogBuilder
                            .setMessage(Html.fromHtml(MainActivity.getStringSingle(string.prompt_BluetoothOn)))
                            .setCancelable(true)
                            .setPositiveButton(
                                yes,
                                object : DialogInterface.OnClickListener {
                                    override fun onClick(dialog: DialogInterface, id: Int) {
                                        // if this button is clicked, close
                                        // current activity
                                        setSwitchPreferenceStatus(preference, SETTING_DEVICE_USE_BACKGROUND_MODE, true)
                                        dialog.cancel()
                                    }
                                },
                            )
                            .setNegativeButton(
                                no,
                                object : DialogInterface.OnClickListener {
                                    override fun onClick(dialog: DialogInterface, id: Int) {
                                        // if this button is clicked, just close
                                        // the dialog box and do nothing
                                        setSwitchPreferenceStatus(preference, SETTING_DEVICE_USE_BACKGROUND_MODE, false)
                                        dialog.cancel()
                                    }
                                },
                            )

                        // create alert dialog
                        val alertDialog = alertDialogBuilder.create()

                        // show it
                        alertDialog.show()

                        // Block the click by default as the actual result is handled by the dialog
                        return false
                    }

                    return true
                }
            }

            /*
            findPreference(SETTING_LOGGING_USE_SD_CARD).setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                @Override
                public boolean onPreferenceClick(final Preference preference) {
                    // add code here to check external SDcard is avail, writeable and has sufficient space
                    if (!MainActivity.getInstance().isExternalStorageWritable()) {
                        final Context context = getActivity();
                        AlertDialog.Builder alertDialogBuilder = new AlertDialog.Builder(context);

                        // set title
                        alertDialogBuilder.setTitle(R.string.prompt_Sorry);

                        // set dialog message
                        alertDialogBuilder
                                .setMessage(Html.fromHtml(MainActivity.getStringSingle(R.string.prompt_NoSd)))
                                .setCancelable(true)
                                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface dialog, int id) {
                                        // if this button is clicked, close
                                        // current activity
                                        setSwitchPreferenceStatus(((SwitchPreference) preference), SETTING_LOGGING_USE_SD_CARD, false);
                                        dialog.cancel();
                                    }
                                });

                        // create alert dialog
                        AlertDialog alertDialog = alertDialogBuilder.create();

                        // show it
                        alertDialog.show();
                        MainActivity.dataExportMode = false; // due to SDcard not writeable

                        return false;
                    }

                    return true;
                }
            });*/

            // On debug log check
            findPreference<Preference>(SETTING_LOGGING_DEBUG_LOG)?.onPreferenceClickListener = object : Preference.OnPreferenceClickListener {
                override fun onPreferenceClick(preference: Preference): Boolean {
                    // add code here to check external SDcard is avail, writeable and has sufficient space
                    val sdcardCheck = Environment.MEDIA_MOUNTED == Environment.getExternalStorageState() // check for space later
                    if (!sdcardCheck) {
                        val context: Context? = activity
                        val alertDialogBuilder = AlertDialog.Builder(context)

                        // set title
                        alertDialogBuilder.setTitle(string.prompt_Sorry)

                        // set dialog message
                        alertDialogBuilder
                            .setMessage(Html.fromHtml(MainActivity.getStringSingle(string.prompt_NoSd)))
                            .setCancelable(true)
                            .setPositiveButton(
                                "OK",
                                object : DialogInterface.OnClickListener {
                                    override fun onClick(dialog: DialogInterface, id: Int) {
                                        // if this button is clicked, close
                                        // current activity
                                        setSwitchPreferenceStatus(((preference as SwitchPreference?)!!), SETTING_LOGGING_DEBUG_LOG, false)
                                        dialog.cancel()
                                    }
                                },
                            )

                        // create alert dialog
                        val alertDialog = alertDialogBuilder.create()

                        // show it
                        alertDialog.show()

                        return false
                    }

                    return true
                }
            }

            // On debug fields check
            findPreference<Preference>(SETTING_LOGGING_FIELDS_LOG)?.onPreferenceClickListener = object : Preference.OnPreferenceClickListener {
                override fun onPreferenceClick(preference: Preference): Boolean {
                    // add code here to check external SDcard is avail, writeable and has sufficient space
                    val sdcardCheck = Environment.MEDIA_MOUNTED == Environment.getExternalStorageState() // check for space later
                    if (!sdcardCheck) {
                        val context: Context? = activity
                        val alertDialogBuilder = AlertDialog.Builder(context)

                        // set title
                        alertDialogBuilder.setTitle(string.prompt_Sorry)

                        // set dialog message
                        alertDialogBuilder
                            .setMessage(Html.fromHtml(MainActivity.getStringSingle(string.prompt_NoSd)))
                            .setCancelable(true)
                            .setPositiveButton(
                                "OK",
                                object : DialogInterface.OnClickListener {
                                    override fun onClick(dialog: DialogInterface, id: Int) {
                                        // if this button is clicked, close
                                        // current activity
                                        setSwitchPreferenceStatus(((preference as SwitchPreference?)!!), SETTING_LOGGING_FIELDS_LOG, false)
                                        dialog.cancel()
                                    }
                                },
                            )

                        // create alert dialog
                        val alertDialog = alertDialogBuilder.create()

                        // show it
                        alertDialog.show()

                        return false
                    }

                    return true
                }
            }
        }

        private fun loadDeviceSettings() {
            // Device address
            val deviceAddress = findPreference<Preference?>(SETTING_DEVICE_ADDRESS) as EditTextPreference?
            deviceAddress?.setText(settings.getString(SETTING_DEVICE_ADDRESS, ""))

            // Device type
            val deviceType = findPreference<Preference?>(SETTING_DEVICE_TYPE) as ListPreference?
            deviceType?.setValue(settings.getString(SETTING_DEVICE_TYPE, DEVICE_TYPE_ELM_327))

            // Use ISOTP
            val btUseIsotp = findPreference<Preference?>(SETTING_DEVICE_USE_ISOTP_FIELDS) as SwitchPreference?
            btUseIsotp?.setChecked(settings.getBoolean(SETTING_DEVICE_USE_ISOTP_FIELDS, false))

            // Use background mode
            val btUseBackground = findPreference<Preference?>(SETTING_DEVICE_USE_BACKGROUND_MODE) as SwitchPreference?
            btUseBackground?.setChecked(settings.getBoolean(SETTING_DEVICE_USE_BACKGROUND_MODE, false))

            // Device choice: load devices list
            val devicesList = findPreference<ListPreference?>(SETTING_DEVICE_CHOICE)
            tryTofillDeviceList()
            val deviceAddressValue: String = settings.getString(SETTING_DEVICE_ADDRESS, "") ?: ""
            val deviceNameValue: String = settings.getString(SETTING_DEVICE_NAME, "") ?: ""
            val deviceTypeValue: String = settings.getString(SETTING_DEVICE_TYPE, "") ?: ""

            if (deviceNameValue.lowercase(Locale.getDefault()).startsWith(DEVICE_NAME_HTTP_GATEWAY)) {
                devicesList?.setValue(DEVICE_TYPE_HTTP_GATEWAY)
                // deviceAddressValue = settings.getString(SETTING_DEVICE_HTTP_GATEWAY, "");
            } else if (deviceTypeValue == DEVICE_TYPE_ELM_WIFI || deviceAddressValue.startsWith(WifiTransport.ADDRESS_PREFIX)) {
                devicesList?.setValue(DEVICE_VALUE_WIFI)
            } else if (deviceTypeValue == DEVICE_TYPE_USB || deviceAddressValue.startsWith("USB:")) {
                // USB device selected - set the value to the stored USB device identifier
                devicesList?.setValue(deviceAddressValue)
            } else if (deviceAddressValue.isEmpty()) {
                devicesList?.setValueIndex(0)
            } else {
                devicesList?.setValue(deviceAddressValue)
            }

            // Propagate device settings to other fields (false = not user selection, don't open USB list)
            applyDeviceSettings(
                settings.getString(SETTING_DEVICE_NAME, "") ?: "",
                deviceAddressValue,
                false,
            )
        }

        private fun loadCarSettings() {
            // Car model
            val carModel = findPreference<Preference?>(SETTING_CAR_MODEL) as ListPreference?
            carModel?.entryValues = CAR_MODELS_VALUES
            carModel?.entries = CAR_MODELS_LABELS
            carModel?.setValue(settings.getInt(SETTING_CAR_MODEL, MainActivity.CAR_ZOE_Q210.toInt()).toString())
        }

        private fun loadSecuritySettings() {
            // Nothing for now
        }

        private fun loadDisplaySettings() {
            // Display theme
            val theme = findPreference<Preference?>(SETTING_DISPLAY_THEME) as ListPreference?
            theme?.entryValues = DISPLAY_THEMES_VALUES
            theme?.setValue(settings.getInt(SETTING_DISPLAY_THEME, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM).toString())

            // Display toast level
            val toastLevel = findPreference<Preference?>(SETTING_DISPLAY_TOAST_LEVEL) as ListPreference?
            toastLevel?.entryValues = DISPLAY_TOAST_LEVELS_VALUES
            toastLevel?.setValue(settings.getInt(SETTING_DISPLAY_TOAST_LEVEL, MainActivity.TOAST_NONE.toInt()).toString())

            // Startup activity
            fillStartupActivityList()
        }

        private fun loadLoggingSettings() {
            // Nothing for now
        }

        private fun loadInfo() {
            // Display build version
            val versionInfo = findPreference<EditTextPreference?>(INFO_APP_VERSION_LABEL)

            try {
                // Gradle reuses the configured TIMESTAMP across local builds, so for debug builds
                // the install time tells better which build is running
                val buildTime = if (BuildConfig.DEBUG) {
                    requireContext().packageManager.getPackageInfo(requireContext().packageName, 0).lastUpdateTime
                } else {
                    BuildConfig.TIMESTAMP
                }
                val buildDate = Date(buildTime)
                val sdf = SimpleDateFormat(MainActivity.getStringSingle(string.format_YMDHM), Locale.getDefault())
                val version: String =
                    MainActivity.getStringSingle(string.version) + BuildConfig.VERSION_NAME + " (" + BuildConfig.BUILD_TYPE + "-" + BuildConfig.BRANCH + ") " +
                        MainActivity.getStringSingle(
                            string.build,
                        ) + sdf.format(buildDate)
                versionInfo?.title = version
            } catch (e: Exception) {
                Crashlytics.logException(e)
            }
        }

        private fun saveCarSettings(editor: SharedPreferences.Editor) {
            // Car model
            editor.putInt(SETTING_CAR_MODEL, (findPreference<Preference?>(SETTING_CAR_MODEL) as ListPreference).value.toInt())
        }

        private fun saveDisplaySettings(editor: SharedPreferences.Editor) {
            // Display theme
            editor.putInt(SETTING_DISPLAY_THEME, (findPreference<Preference?>(SETTING_DISPLAY_THEME) as ListPreference).value.toInt())

            // Display toast level
            editor.putInt(SETTING_DISPLAY_TOAST_LEVEL, (findPreference<Preference?>(SETTING_DISPLAY_TOAST_LEVEL) as ListPreference).value.toInt())

            // Startup activity or menu
            val activitiesList = findPreference<Preference?>(SETTING_DISPLAY_STARTUP_ACTIVITY) as ListPreference?
            val startupChoice = activitiesList!!.value
            if (startupChoice.startsWith("m")) {
                editor.remove(SETTING_DISPLAY_STARTUP_ACTIVITY)
                editor.putInt(SETTING_DISPLAY_STARTUP_MENU, startupChoice.substring(1).toInt())
            } else {
                // Find the menu corresponding to the selected activity to add it as parent
                var menuFound = false
                for (menu in arrayOf<String>("MAIN", "TECHNICAL", "EXPERIMENTAL", "CUSTOM")) {
                    val activityCategory: IntArray?
                    try {
                        activityCategory = ActivityRegistry::class.java.getField("ACTIVITIES_" + menu).get(null) as IntArray?
                    } catch (e: NoSuchFieldException) {
                        // If the activity group is not found, go to the next
                        continue
                    } catch (e: IllegalAccessException) {
                        continue
                    }
                    for (activity in activityCategory!!) {
                        if (activity == startupChoice.toInt()) {
                            menuFound = true
                            try {
                                editor.putInt(SETTING_DISPLAY_STARTUP_MENU, (MainActivity::class.java.getField("MENU_" + menu).get(null) as Int?)!!)
                            } catch (e: IllegalAccessException) {
                                // Fail silently
                            } catch (e: NoSuchFieldException) {
                            }
                        }
                    }
                }

                if (!menuFound) {
                    editor.remove(SETTING_DISPLAY_STARTUP_MENU)
                }
                editor.putInt(SETTING_DISPLAY_STARTUP_ACTIVITY, startupChoice.toInt())
            }
        }

        private fun bindActionButtons() {
            // CanSee settings
            val btnCanSeeSettings = findPreference<Preference?>(BTN_CAN_SEE_SETTINGS)
            btnCanSeeSettings?.onPreferenceClickListener = object : Preference.OnPreferenceClickListener {
                override fun onPreferenceClick(preference: Preference): Boolean {
                    val intent = Intent(activity, CanSeeActivity::class.java)
                    startActivityForResult(intent, 4)

                    return true
                }
            }

            // Log settings
            val btnLoggingSettings = findPreference<Preference?>(BTN_LOGGING_SETTINGS)
            btnLoggingSettings?.onPreferenceClickListener = object : Preference.OnPreferenceClickListener {
                override fun onPreferenceClick(preference: Preference): Boolean {
                    val intent = Intent(activity, LoggingActivity::class.java)
                    startActivityForResult(intent, 4)

                    return true
                }
            }

            // Clear cached data
            val btnClearCache = findPreference<Preference?>(BTN_CLEAR_CACHE)
            btnClearCache?.onPreferenceClickListener = object : Preference.OnPreferenceClickListener {
                override fun onPreferenceClick(preference: Preference): Boolean {
                    // Clear settings
                    val editor = settings.edit()
                    editor.clear()
                    editor.apply()

                    // Clear data file
                    val preferenceManager = getPreferenceManager()
                    preferenceManager.setSharedPreferencesName(MainActivity.DATA_FILE)
                    preferenceManager.setSharedPreferencesMode(0)
                    val dataSettings = preferenceManager.getSharedPreferences()
                    dataSettings?.edit()?.clear()?.apply()

                    // Clear database
                    val cds = CanzeDataSource.instance
                    if (cds != null) CanzeDataSource.instance?.clear()

                    MainActivity.fields.clearAllFields()
                    MainActivity.toast(MainActivity.TOAST_NONE.toInt(), string.toast_CacheCleared)

                    return true
                }
            }

            // Configure custom fragment
            val btnCustomFragment = findPreference<Preference?>(BTN_CUSTOM_FRAGMENT)
            btnCustomFragment?.onPreferenceClickListener = object : Preference.OnPreferenceClickListener {
                override fun onPreferenceClick(preference: Preference): Boolean {
                    val i = Intent(activity, SettingsCustomActivity::class.java)
                    startActivity(i)

                    return true
                }
            }
        }

        private fun applyDeviceSettings(choiceLabel: String, choiceValue: String, isUserSelection: Boolean = false) {
            val deviceAddress = findPreference<Preference?>(SETTING_DEVICE_ADDRESS) as EditTextPreference?
            val deviceType = findPreference<Preference?>(SETTING_DEVICE_TYPE) as ListPreference?
            val useIsotp = findPreference<Preference?>(SETTING_DEVICE_USE_ISOTP_FIELDS) as SwitchPreference?

            // Set fields depending on the detected dongle type
            if (choiceLabel.lowercase(Locale.getDefault()).startsWith(DEVICE_NAME_HTTP_GATEWAY)) {
                // Enable manual address selection
                deviceAddress?.isEnabled = true
                // Set gateway address
                deviceAddress?.setText(settings.getString(SETTING_DEVICE_HTTP_GATEWAY, ""))
                // Set device type and disable field
                deviceType?.setValue(DEVICE_TYPE_HTTP_GATEWAY)
                deviceType?.isEnabled = false
            } else if (choiceValue.startsWith(WifiTransport.ADDRESS_PREFIX) ||
                (!isUserSelection && DEVICE_TYPE_ELM_WIFI == settings.getString(SETTING_DEVICE_TYPE, ""))
            ) {
                // WiFi dongle selected. Keep an address the user has entered before
                val storedAddress: String = settings.getString(SETTING_DEVICE_ADDRESS, "") ?: ""
                val storedIsWifi = DEVICE_TYPE_ELM_WIFI == settings.getString(SETTING_DEVICE_TYPE, "")
                val address = if (storedIsWifi && !storedAddress.isEmpty()) storedAddress else choiceValue

                deviceAddress?.setText(address)
                deviceAddress?.isEnabled = true
                deviceType?.setValue(DEVICE_TYPE_ELM_WIFI)
                deviceType?.isEnabled = false
                useIsotp?.setChecked(true)

                if (isUserSelection) {
                    val editor = settings.edit()
                    editor.putString(SETTING_DEVICE_NAME, choiceLabel)
                    editor.putString(SETTING_DEVICE_ADDRESS, address)
                    editor.putString(SETTING_DEVICE_TYPE, DEVICE_TYPE_ELM_WIFI)
                    editor.apply()
                }
            } else if (choiceValue.startsWith(BleTransport.ADDRESS_PREFIX)) {
                // BLE dongle selected
                deviceAddress?.setText(choiceValue)
                deviceAddress?.isEnabled = false
                deviceType?.setValue(DEVICE_TYPE_ELM_BLE)
                deviceType?.isEnabled = false
                useIsotp?.setChecked(true)

                if (isUserSelection) {
                    val editor = settings.edit()
                    editor.putString(SETTING_DEVICE_NAME, choiceLabel)
                    editor.putString(SETTING_DEVICE_ADDRESS, choiceValue)
                    editor.putString(SETTING_DEVICE_TYPE, DEVICE_TYPE_ELM_BLE)
                    editor.apply()
                }
            } else if (choiceValue.startsWith("USB:")) {
                // USB device selected
                MainActivity.debug("USB device selected: " + choiceLabel + " (" + choiceValue + ")")

                // Set UI fields (setText persists the value, so it must be the address, not the label)
                deviceAddress?.setText(choiceValue)
                deviceAddress?.isEnabled = false
                deviceType?.setValue(DEVICE_TYPE_USB)
                deviceType?.isEnabled = false
                useIsotp?.setChecked(true)

                // Save device info to preferences
                if (isUserSelection) {
                    val editor = settings.edit()
                    editor.putString(SETTING_DEVICE_NAME, choiceLabel)
                    editor.putString(SETTING_DEVICE_ADDRESS, choiceValue)
                    editor.putString(SETTING_DEVICE_TYPE, DEVICE_TYPE_USB)
                    editor.apply()
                }
            } else if (choiceLabel.lowercase(Locale.getDefault()).startsWith(DEVICE_NAME_CAN_SEE)) {
                // Set device address
                deviceAddress?.setText(choiceValue)
                // Disable manual address selection
                deviceAddress?.isEnabled = false
                // Set device type and disable field
                deviceType?.setValue(DEVICE_TYPE_CAN_SEE)
                deviceType?.isEnabled = false
                // Set ISOTP to false
                useIsotp?.setChecked(false)
            } else {
                // Set device address
                deviceAddress?.setText(choiceValue)
                // Disable manual address selection
                deviceAddress?.isEnabled = false
                // Set device type to ELM by default and disable field
                deviceType?.setValue(DEVICE_TYPE_ELM_327)
                deviceType?.isEnabled = false
                // Set ISOTP to true
                useIsotp?.setChecked(true)
            }
        }

        private fun tryTofillDeviceList() {
            // get the bluetooth adapter
            val bluetoothAdapter = BluetoothAdapter.getDefaultAdapter()
            if (bluetoothAdapter == null) {
                MainActivity.toast(MainActivity.TOAST_NONE.toInt(), string.toast_NoBluetooth)
            } else {
                if (!bluetoothAdapter.isEnabled) {
                    // launch the system activity
                    val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                    startActivityForResult(enableBtIntent, MainActivity.REQUEST_ENABLE_BT)
                }
            }
            fillDeviceList() // if no BT, still allow the http devices
        }

        private fun bleScanPermissions(): Array<String> = if (Build.VERSION.SDK_INT > Build.VERSION_CODES.R) {
            arrayOf<String>(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf<String>(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        @Suppress("deprecation")
        override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
            super.onRequestPermissionsResult(requestCode, permissions, grantResults)
            if (requestCode != REQUEST_BLE_SCAN_PERMISSIONS) return
            for (result in grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Bluetooth scan permission is needed to find BLE dongles")
                    return
                }
            }
            startBleScan()
        }

        /**
         * Scan for BLE dongles and let the user pick one. Likely OBD dongles are listed first.
         */
        @Suppress("deprecation")
        @SuppressLint("MissingPermission") // checked right below
        private fun startBleScan() {
            val context: Context? = activity
            if (context == null) return
            val adapter = BluetoothAdapter.getDefaultAdapter()
            if (adapter == null || !adapter.isEnabled) {
                MainActivity.toast(MainActivity.TOAST_NONE.toInt(), string.toast_NoBluetooth)
                return
            }
            for (permission in bleScanPermissions()) {
                if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(bleScanPermissions(), REQUEST_BLE_SCAN_PERMISSIONS)
                    return
                }
            }
            val scanner = adapter.bluetoothLeScanner
            if (scanner == null) {
                MainActivity.toast(MainActivity.TOAST_NONE.toInt(), string.toast_NoBluetooth)
                return
            }

            val labels: MutableList<String?> = ArrayList<String?>()
            val addresses: MutableList<String?> = ArrayList<String?>()
            val listAdapter = ArrayAdapter<String?>(context, android.R.layout.simple_list_item_1, labels)
            val handler = Handler(Looper.getMainLooper())
            val scanning = booleanArrayOf(true)

            val callback: ScanCallback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    handler.post(
                        Runnable {
                            val address = BleTransport.ADDRESS_PREFIX + result.device.address
                            if (addresses.contains(address)) return@Runnable
                            var name = result.scanRecord?.deviceName
                            if (name == null) {
                                try {
                                    name = result.device.name
                                } catch (e: SecurityException) {
                                    // keep it null
                                }
                            }
                            if (name == null || name.trim { it <= ' ' }.isEmpty()) return@Runnable // OBD dongles always advertise a name

                            val label = name.trim { it <= ' ' } + " (BLE)\n" + result.device.address
                            val position = if (looksLikeObdDongle(name)) 0 else labels.size
                            labels.add(position, label)
                            addresses.add(position, address)
                            listAdapter.notifyDataSetChanged()
                        },
                    )
                }

                override fun onScanFailed(errorCode: Int) {
                    MainActivity.debug("BLE scan failed: " + errorCode)
                    MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "BLE scan failed (" + errorCode + ")")
                }
            }

            val stopScan = Runnable {
                if (!scanning[0]) return@Runnable
                scanning[0] = false
                try {
                    scanner.stopScan(callback)
                } catch (e: SecurityException) {
                    // Bluetooth was switched off or the permission revoked meanwhile
                } catch (e: IllegalStateException) {
                }
            }

            val dialog = AlertDialog.Builder(context)
                .setTitle("Searching BLE dongles…")
                .setAdapter(
                    listAdapter,
                    DialogInterface.OnClickListener { d: DialogInterface?, which: Int ->
                        stopScan.run()
                        selectBleDongle(labels.get(which)!!, addresses.get(which)!!)
                    },
                )
                .setNegativeButton(android.R.string.cancel, null)
                .setOnDismissListener(DialogInterface.OnDismissListener { d: DialogInterface? -> stopScan.run() })
                .create()
            dialog.show()

            scanner.startScan(callback)
            handler.postDelayed(
                Runnable {
                    stopScan.run()
                    if (dialog.isShowing) dialog.setTitle("BLE dongles found: " + labels.size)
                },
                BLE_SCAN_DURATION,
            )
        }

        private fun selectBleDongle(label: String, address: String) {
            applyDeviceSettings(label, address, true)
            fillDeviceList()
            val devicesList = findPreference<ListPreference?>(SETTING_DEVICE_CHOICE)
            if (devicesList != null) devicesList.setValue(address)
        }

        fun fillDeviceList() {
            // Get current device info
            val deviceAddress: String = (settings.getString(SETTING_DEVICE_ADDRESS, null) ?: "")
            val deviceName: String = settings.getString(SETTING_DEVICE_NAME, "") ?: ""
            MainActivity.debug("SELECT: deviceAddress = " + deviceAddress)
            MainActivity.debug("SELECT: deviceName = " + deviceName)

            // Create labels and values arrays
            val listLabels: MutableList<CharSequence?> = ArrayList<CharSequence?>()
            val listValues: MutableList<CharSequence?> = ArrayList<CharSequence?>()

            val selectedIndex = -1

            // int i = 0; // activateing the selection is now done in loadDeviceSettings

            // Get the bluetooth adapter
            val bluetoothAdapter = BluetoothAdapter.getDefaultAdapter()
            if (bluetoothAdapter != null) {
                // get the devices
                val pairedDevices = bluetoothAdapter.bondedDevices
                // if there are paired devices
                if (pairedDevices.size > 0) {
                    // loop through paired devices
                    for (device in pairedDevices) {
                        // add the name and address to an array adapter to show in a ListView
                        // see https://stackoverflow.com/questions/20658142/getting-the-renamed-name-of-an-android-bluetoothdevice
                        var deviceAlias = device.name
                        try {
                            // getAliasName is preferred as it returns the user naming. This simplifies
                            // identification if having several dongles, so you can name them "KONNWEI", "blue"
                            // etcetera in Android's Bluetooth settings.
                            // this will lint warning as getAliasName has @hide set.
                            val method = device.javaClass.getMethod("getAliasName")
                            // getMethod is supposed never to return null, but raise an exception instead
                            // if (method != null) {
                            deviceAlias = method.invoke(device) as String?
                            // }
                        } catch (e: Exception) {
                            // do nothing. Trapping here is no problem, as we already have the name
                        }

                        listLabels.add(deviceAlias + "\n" + device.address)
                        listValues.add(device.address)

                        // Set selected index if the device equals the one in the settings
                        if (deviceAlias != null && deviceAlias == deviceName) {
                            // selectedIndex = i; // plus one as HTTP is always first in list
                            // MainActivity.debug("SELECT: found = "+i+" ("+deviceAlias+")");
                        }
                        // i++;
                    }
                }
            }

            // Add a static entry for the HTTP Gateway
            listLabels.add("HTTP Gateway\n-")
            listValues.add(DEVICE_TYPE_HTTP_GATEWAY)

            // WiFi ELM327 dongles: connect the phone to the dongle's WiFi network first. The
            // address (IP:port) can be changed in the device address field
            listLabels.add("WiFi ELM327\n" + WifiTransport.DEFAULT_HOST + ":" + WifiTransport.DEFAULT_PORT)
            listValues.add(DEVICE_VALUE_WIFI)

            // the BLE dongle chosen earlier (BLE dongles are not paired, so they are not listed above)
            val storedAddress: String = settings.getString(SETTING_DEVICE_ADDRESS, "") ?: ""
            if (storedAddress.startsWith(BleTransport.ADDRESS_PREFIX)) {
                listLabels.add(settings.getString(SETTING_DEVICE_NAME, "BLE dongle"))
                listValues.add(storedAddress)
            }

            listLabels.add("+ Scan for BLE dongles…\n")
            listValues.add(DEVICE_VALUE_SCAN_BLE)

            // shortcut to pair a new Bluetooth dongle (only paired devices are listed above)
            listLabels.add("+ Pair new Bluetooth device…\n")
            listValues.add(DEVICE_VALUE_PAIR_NEW)

            // Add all available USB devices
            try {
                val usbManager = requireActivity().getSystemService(USB_SERVICE) as UsbManager?
                if (usbManager != null) {
                    val availableDrivers =
                        UsbSerialProber.getDefaultProber().findAllDrivers(usbManager)

                    for (driver in availableDrivers) {
                        for (port in driver.ports) {
                            val device = driver.device
                            val usbDeviceName = String.format(
                                "USB: 0x%04x/0x%04x (Port %d)",
                                device.vendorId,
                                device.productId,
                                port.portNumber,
                            )
                            val usbDeviceValue = "USB:" + device.deviceId + ":" + port.portNumber

                            listLabels.add(usbDeviceName + "\n" + driver.javaClass.simpleName)
                            listValues.add(usbDeviceValue)
                        }
                    }
                }
            } catch (e: Exception) {
                MainActivity.debug("Failed to enumerate USB devices: " + e.message)
            }

            // if ("HTTP Gateway".equals(deviceName))
            //    selectedIndex = i;

            // Map the labels/values to the list
            val devicesList = findPreference<Preference?>(SETTING_DEVICE_CHOICE) as ListPreference?
            devicesList?.entries = listLabels.toTypedArray<CharSequence?>()
            devicesList?.entryValues = listValues.toTypedArray<CharSequence?>()

            // Select the actual device
            // devicesList.setValueIndex(selectedIndex == -1 ? i : selectedIndex);
        }

        fun fillStartupActivityList() {
            // Get the ListPreference
            val startupActivities = findPreference<Preference?>(SETTING_DISPLAY_STARTUP_ACTIVITY) as ListPreference?

            // Create labels and values arrays
            val listLabels: MutableList<CharSequence?> = ArrayList<CharSequence?>()
            val listValues: MutableList<CharSequence?> = ArrayList<CharSequence?>()

            // Iterate over the different activity categories and add the list items
            for (menu in arrayOf<String>("MAIN", "TECHNICAL", "EXPERIMENTAL", "CUSTOM")) {
                // Add the menu item
                try {
                    val resId = getResId("menu_" + capitalizeString(menu), string::class.java)
                    listValues.add("m" + MainActivity::class.java.getField("MENU_" + menu).get(null))
                    listLabels.add("-- " + getString(resId) + " --")
                } catch (e: NoSuchFieldException) {
                    // Fail silently as we won't add the menu if the field does not exist
                } catch (e: SecurityException) {
                } catch (e: IllegalAccessException) {
                } catch (e: NotFoundException) {
                }

                // Add activity items from the menu
                val activityCategory: IntArray?
                try {
                    activityCategory = ActivityRegistry::class.java.getField("ACTIVITIES_" + menu).get(null) as IntArray?
                } catch (e: NoSuchFieldException) {
                    // If the activity group is not found, go to the next
                    continue
                } catch (e: IllegalAccessException) {
                    continue
                }

                for (i in activityCategory!!) {
                    val activity = ActivityRegistry.instance.getById(i) ?: continue
                    listLabels.add(activity.title)
                    listValues.add(i.toString())
                }
            }

            // Load values
            startupActivities?.entries = listLabels.toTypedArray<CharSequence?>()
            startupActivities?.entryValues = listValues.toTypedArray<CharSequence?>()

            // Set selected value
            val selectedStartupActivity = settings.getInt(SETTING_DISPLAY_STARTUP_ACTIVITY, -1)
            val selectedStartupMenu = settings.getInt(SETTING_DISPLAY_STARTUP_MENU, -1)
            if (selectedStartupMenu > -1) {
                startupActivities?.setValue("m" + selectedStartupMenu)
            } else if (selectedStartupActivity > -1) {
                startupActivities?.setValue(selectedStartupActivity.toString())
            } else {
                startupActivities?.setValueIndex(0)
            }
        }

        fun saveSettings() {
            // double check if settings is set. We've seen crashes on that
            if (settings == null) return

            // Using the fragment, all visible settings are automatically saved, we need to save
            // the "meta" (without View) settings
            val editor = settings.edit()
            val devicesList = findPreference<Preference?>(SETTING_DEVICE_CHOICE) as ListPreference?
            if (devicesList != null && devicesList.getEntry() != null) {
                val device = devicesList.getEntry().toString()
                editor.putString(SETTING_DEVICE_NAME, device)
                if (device.lowercase(Locale.getDefault()).startsWith(DEVICE_NAME_HTTP_GATEWAY)) {
                    val url = findPreference<EditTextPreference?>(SETTING_DEVICE_ADDRESS)
                    editor.putString(SETTING_DEVICE_HTTP_GATEWAY, url?.text?.replace("http:", "https:"))
                }
            }

            // As we use ListPreference that only accept string, we have to manually save some
            // non-string settings
            saveCarSettings(editor)
            saveDisplaySettings(editor)

            // Remove the visible "meta" fields from the settings as they are not needed there
            editor.remove(SETTING_DEVICE_CHOICE)

            // Save to file
            editor.apply()
        }

        private fun setSwitchPreferenceStatus(
            preference: SwitchPreference, setting: String?,
            status: Boolean,
        ) {
            val editor = settings.edit()
            preference.setChecked(status)
            editor.putBoolean(setting, status).apply()
        }

        companion object {
            private const val REQUEST_BLE_SCAN_PERMISSIONS = 201
            private const val BLE_SCAN_DURATION: Long = 15000

            private fun looksLikeObdDongle(name: String): Boolean {
                val upper = name.uppercase(Locale.getDefault())
                for (hint in arrayOf<String>("OBD", "ELM", "VLINK", "VGATE", "ICAR", "VEEPEAK", "KONNWEI", "CAR", "V-LINK", "IOS-", "ANDROID-")) {
                    if (upper.contains(hint)) return true
                }
                return false
            }
        }
    }

    companion object {
        // Settings keys
        // -> Device
        const val SETTING_DEVICE_CHOICE: String = "btDeviceChoice"
        const val SETTING_DEVICE_NAME: String = "btDeviceName"
        const val SETTING_DEVICE_TYPE: String = "btDeviceType"
        const val SETTING_DEVICE_ADDRESS: String = "btDeviceAddress"
        const val SETTING_DEVICE_HTTP_GATEWAY: String = "btHttpGateway"
        const val SETTING_DEVICE_USE_ISOTP_FIELDS: String = "btUseIsotp"
        const val SETTING_DEVICE_USE_BACKGROUND_MODE: String = "btUseBackgroundMode"

        // -> Car
        const val SETTING_CAR_MODEL: String = "carModel"
        const val SETTING_CAR_USE_MILES: String = "carUseMiles"

        // -> Security
        const val SETTING_SECURITY_SAFE_MODE: String = "securitySafeMode"

        // -> Display
        const val SETTING_DISPLAY_THEME: String = "displayTheme"
        const val SETTING_DISPLAY_TOAST_LEVEL: String = "displayToastLevel"
        const val SETTING_DISPLAY_STARTUP_ACTIVITY: String = "displayStartupActivity"
        const val SETTING_DISPLAY_STARTUP_MENU: String = "displayStartupMenu"

        // -> Logging
        const val SETTING_LOGGING_DEBUG_LOG: String = "loggingDebugLog"
        const val SETTING_LOGGING_FIELDS_LOG: String = "loggingFieldLog"
        const val SETTING_LOGGING_USE_SD_CARD: String = "loggingUseSdCard"

        // -> Info
        const val INFO_APP_VERSION_LABEL: String = "lblVersionInfo"

        // -> App
        const val SETTING_APP_OLD_SETTINGS_MIGRATED: String = "appOldSettingsMigrated"
        const val SETTING_APP_OLD_SETTINGS_VALUES: String = "appOldSettingsValues"
        const val SETTING_APP_DISCLAIMER_SEEN: String = "appDisclaimerSeen"
        const val SETTING_APP_VERSION: String = "appVersion"

        // -> Actions & buttons
        const val BTN_LOGGING_SETTINGS: String = "btnLoggingSettings"
        const val BTN_CAN_SEE_SETTINGS: String = "btnCanSeeSettings"
        const val BTN_CLEAR_CACHE: String = "btnClearCache"
        const val BTN_CUSTOM_FRAGMENT: String = "btnCustomFragment"

        // Bluetooth devices types
        const val DEVICE_TYPE_HTTP_GATEWAY: String = "Http"
        const val DEVICE_TYPE_ELM_327: String = "ELM327"
        const val DEVICE_TYPE_CAN_SEE: String = "CanSee"
        const val DEVICE_TYPE_ELM_HTTP: String = "ELM327Http"
        const val DEVICE_TYPE_BOB_DUE: String = "Bob Due"
        const val DEVICE_TYPE_USB: String = "USB"

        // Bluetooth devices names used to compare settings values
        const val DEVICE_NAME_HTTP_GATEWAY: String = "http gateway"
        const val DEVICE_NAME_CAN_SEE: String = "cansee"
        const val DEVICE_NAME_USB: String = "usb"
        const val DEVICE_TYPE_ELM_WIFI: String = "ELM327Wifi"
        val DEVICE_VALUE_WIFI: String = WifiTransport.ADDRESS_PREFIX + WifiTransport.DEFAULT_HOST + ":" + WifiTransport.DEFAULT_PORT
        const val DEVICE_VALUE_PAIR_NEW: String = "PAIR_NEW"
        const val DEVICE_TYPE_ELM_BLE: String = "ELM327Ble"
        const val DEVICE_VALUE_SCAN_BLE: String = "SCAN_BLE"

        // Car models
        val CAR_MODELS_LABELS: Array<CharSequence?> = arrayOf<CharSequence?>(
            "ZOE Q210 (ZE22)",
            "ZOE R240 (ZE22)",
            "ZOE Q90 (ZE40)",
            "ZOE R90/R110 (ZE40)",
            "ZOE Ph2 R110/R135 (ZE50)",
            "DACIA SPRING",
            "TWINGO 3 Ph2 (unsupported)",
            "TWIZY (unsupported)",
        )
        val CAR_MODELS_VALUES: Array<CharSequence?> = arrayOf<CharSequence?>(
            MainActivity.CAR_ZOE_Q210.toInt().toString(),
            MainActivity.CAR_ZOE_R240.toInt().toString(),
            MainActivity.CAR_ZOE_Q90.toInt().toString(),
            MainActivity.CAR_ZOE_R90.toInt().toString(),
            MainActivity.CAR_X10PH2.toInt().toString(),
            MainActivity.CAR_SPRING.toInt().toString(),
            MainActivity.CAR_TWINGO.toInt().toString(),
            MainActivity.CAR_TWIZY.toInt().toString(),
        )

        // Display contrast modes
        val DISPLAY_THEMES_VALUES: Array<CharSequence?> = arrayOf<CharSequence?>(
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM.toString(),
            AppCompatDelegate.MODE_NIGHT_YES.toString(),
            AppCompatDelegate.MODE_NIGHT_NO.toString(),
        )

        // Display toast levels
        val DISPLAY_TOAST_LEVELS_VALUES: Array<CharSequence?> = arrayOf<CharSequence?>(
            MainActivity.TOAST_NONE.toInt().toString(),
            MainActivity.TOAST_ELM.toInt().toString(),
            MainActivity.TOAST_ELMCAR.toInt().toString(),
        )

        fun convertOldSettings(settings: SharedPreferences) {
            // Check if old settings have already been migrated
            if (settings.getBoolean(SETTING_APP_OLD_SETTINGS_MIGRATED, false)) {
                return
            }

            MainActivity.debug("Migrating old settings...")

            // Get the old settings for future use
            val editor = settings.edit()
            val oldSettings = settings.all
            MainActivity.debug("Settings before migration: " + oldSettings.toString())

            // Iterate over all the settings
            var removeSetting: Boolean
            for (entry in oldSettings.entries) {
                val oldValue = entry.value.toString()
                removeSetting = false
                when (entry.key) {
                    "deviceName" -> {
                        editor.putString(SETTING_DEVICE_NAME, oldValue)
                        removeSetting = true
                    }

                    "gatewayUrl" -> {
                        editor.putString(SETTING_DEVICE_HTTP_GATEWAY, oldValue)
                        removeSetting = true
                    }

                    "startActivity" -> {
                        editor.putInt(SETTING_DISPLAY_STARTUP_ACTIVITY, StrToIntDefault(oldValue, 0))
                        removeSetting = true
                    }

                    "deviceAddress" -> {
                        editor.putString(SETTING_DEVICE_ADDRESS, oldValue)
                        removeSetting = true
                    }

                    "device" -> {
                        editor.putString(SETTING_DEVICE_TYPE, oldValue)
                        removeSetting = true
                    }

                    "car" -> {
                        var car: Short = MainActivity.CAR_NONE
                        when (oldValue) {
                            "None" -> car = MainActivity.CAR_NONE
                            "Zoé", "ZOE", "ZOE Q210" -> car = MainActivity.CAR_ZOE_Q210
                            "ZOE R240" -> car = MainActivity.CAR_ZOE_R240
                            "ZOE Q90" -> car = MainActivity.CAR_ZOE_Q90
                            "ZOE R90", "ZOE R90/110" -> car = MainActivity.CAR_ZOE_R90
                            "ZOE ZE50" -> car = MainActivity.CAR_X10PH2
                            "DACIA SPRING" -> car = MainActivity.CAR_SPRING
                        }
                        editor.putInt(SETTING_CAR_MODEL, car.toInt())
                        removeSetting = true
                    }

                    "optDebugLog" -> {
                        editor.putBoolean(SETTING_LOGGING_DEBUG_LOG, oldValue.toBoolean())
                        removeSetting = true
                    }

                    "optToast" -> {
                        editor.putInt(SETTING_DISPLAY_TOAST_LEVEL, StrToIntDefault(oldValue, MainActivity.TOAST_ELMCAR.toInt()))
                        removeSetting = true
                    }

                    "optBTBackground" -> {
                        editor.putBoolean(SETTING_DEVICE_USE_BACKGROUND_MODE, oldValue.toBoolean())
                        removeSetting = true
                    }

                    "optSafe" -> {
                        editor.putBoolean(SETTING_SECURITY_SAFE_MODE, oldValue.toBoolean())
                        removeSetting = true
                    }

                    "optMiles" -> {
                        editor.putBoolean(SETTING_CAR_USE_MILES, oldValue.toBoolean())
                        removeSetting = true
                    }

                    "optAltFields" -> {
                        editor.putBoolean(SETTING_DEVICE_USE_ISOTP_FIELDS, oldValue.toBoolean())
                        removeSetting = true
                    }

                    "optFieldLog" -> {
                        editor.putBoolean(SETTING_LOGGING_FIELDS_LOG, oldValue.toBoolean())
                        removeSetting = true
                    }

                    "optDataExport" -> {
                        editor.putBoolean(SETTING_LOGGING_USE_SD_CARD, oldValue.toBoolean())
                        removeSetting = true
                    }

                    "optDark" -> {
                        editor.putInt(SETTING_DISPLAY_THEME, StrToIntDefault(oldValue, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM))
                        removeSetting = true
                    }

                    "disclaimer" -> {
                        editor.putBoolean(SETTING_APP_DISCLAIMER_SEEN, oldValue.toBoolean())
                        removeSetting = true
                    }

                    "startMenu" -> {
                        editor.putInt(SETTING_DISPLAY_STARTUP_MENU, StrToIntDefault(oldValue, 0))
                        removeSetting = true
                    }
                }

                // Remove the old setting if needed
                if (removeSetting) {
                    editor.remove(entry.key)
                }
            }

            // Mark old settings as converted
            editor.putBoolean(SETTING_APP_OLD_SETTINGS_MIGRATED, true)

            // Save settings
            editor.apply()

            MainActivity.debug("Settings after migration: " + settings.all.toString())
        }

        private fun StrToIntDefault(s: String, defaultValue: Int): Int {
            try {
                return s.toInt()
            } catch (e: Exception) {
                return defaultValue
            }
        }
    }
}
