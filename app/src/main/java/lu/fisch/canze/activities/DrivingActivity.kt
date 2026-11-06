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

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import java.util.Locale
import kotlin.Boolean
import kotlin.ClassCastException
import kotlin.Int
import kotlin.NumberFormatException
import kotlin.String
import lu.fisch.canze.R
import lu.fisch.canze.R.string
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

class DrivingActivity :
    CanzeActivity(),
    FieldListener,
    DebugListener {
    private var odo = 0f
    private var destOdo = 0f // have to init from save file
    private var tripBdistance = -1f
    private var tripBenergy = -1f
    private var startBdistance = -1f
    private var startBenergy = -1f
    private var tripDistance = -1f
    private var tripEnergy = -1f
    private var savedTripStart = 0f
    private var realSpeed = 0.0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_driving)

        val distkmToDest = findViewById<TextView>(R.id.LabelDistToDest)
        distkmToDest.setOnClickListener(object : View.OnClickListener {
            override fun onClick(v: View?) {
                setDistanceToDestination()
            }
        })

        val tripConsumption = findViewById<TextView>(R.id.LabelTripConsumption)
        tripConsumption.setOnClickListener(object : View.OnClickListener {
            override fun onClick(v: View?) {
                setSavedTripStart()
            }
        })

        if (MainActivity.milesMode) {
            var tv: TextView
            tv = findViewById<TextView>(R.id.textSpeedUnit)
            tv.text = MainActivity.getStringSingle(string.unit_SpeedMi)
            tv = findViewById<TextView>(R.id.textConsumptionUnit)
            // tv.setText(MainActivity.getStringSingle(R.string.unit_ConsumptionMi));
            tv.text = MainActivity.getStringSingle(string.unit_ConsumptionMiAlt)
        }
    }

    override fun initListeners() {
        getDestOdo()
        getSavedTripStart()

        // Make sure to add ISO-TP listeners grouped by ID
        MainActivity.getInstance().setDebugListener(this)
        addField(Sid.DcPowerOut, 0)
        addField(Sid.Pedal, 0)
        // addField(Sid.DriverBrakeWheel_Torque_Request, 0);
        // addField(Sid.ElecBrakeWheelsTorqueApplied, 0);
        // addField(Sid.Coasting_Torque, 0);
        addField(Sid.TotalPositiveTorque, 0)
        addField(Sid.TotalNegativeTorque, 0)
        addField(Sid.TotalPotentialResistiveWheelsTorque, 0)
        addField(Sid.RealSpeed, 0)
        addField(Sid.SoC, 7200)
        addField(Sid.RangeEstimate, 7200)
        addField(Sid.EVC_Odometer, 6000)
        addField(Sid.TripMeterB, 6000)
        addField(Sid.TripEnergyB, 6000)
    }

    private fun setDistanceToDestination() {
        // don't react if we do not have a live odo yet
        if (odo == 0f) return
        val context: Context = this@DrivingActivity
        val alertDialogBuilder = AlertDialog.Builder(context)
        val inflater = layoutInflater

        // we allow this SuppressLint as this is a pop up Dialog
        @SuppressLint("InflateParams") val distToDestView = inflater.inflate(R.layout.alert_dist_to_dest, null)

        // set dialog message
        alertDialogBuilder
            .setView(distToDestView)
            .setTitle(string.prompt_Distance)
            .setMessage(MainActivity.getStringSingle(string.prompt_SetDistance))
            .setCancelable(true)
            .setPositiveButton(
                string.default_Ok,
                object : DialogInterface.OnClickListener {
                    override fun onClick(dialog: DialogInterface, id: Int) {
                        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager?
                        if (imm != null) imm.toggleSoftInput(InputMethodManager.SHOW_IMPLICIT, 0)
                        val dialogDistToDest = distToDestView.findViewById<EditText?>(R.id.dialog_dist_to_dest)
                        if (dialogDistToDest != null) {
                            try {
                                saveDestOdo(odo + dialogDistToDest.text.toString().toInt())
                            } catch (e: NumberFormatException) {
                                /* do nothing if nonsense is entered */
                            }
                        }
                        dialog.cancel()
                    }
                },
            )
            .setNeutralButton(
                string.button_Double,
                object : DialogInterface.OnClickListener {
                    override fun onClick(dialog: DialogInterface, id: Int) {
                        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager?
                        if (imm != null) imm.toggleSoftInput(InputMethodManager.SHOW_IMPLICIT, 0)
                        val dialogDistToDest = distToDestView.findViewById<EditText?>(R.id.dialog_dist_to_dest)
                        if (dialogDistToDest != null) {
                            try {
                                saveDestOdo(odo + 2 * dialogDistToDest.text.toString().toInt())
                            } catch (e: NumberFormatException) {
                                /* do nothing if nonsense is entered */
                            }
                        }
                        dialog.cancel()
                    }
                },
            )
            .setNegativeButton(
                string.default_Cancel,
                object : DialogInterface.OnClickListener {
                    override fun onClick(dialog: DialogInterface, id: Int) {
                        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager?
                        if (imm != null) imm.toggleSoftInput(InputMethodManager.SHOW_IMPLICIT, 0)
                        dialog.cancel()
                    }
                },
            )

        // create alert dialog
        val alertDialog = alertDialogBuilder.create()

        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager?
        if (imm != null) imm.toggleSoftInput(InputMethodManager.SHOW_FORCED, 0)

        // show it
        alertDialog.show()
    }

    private fun saveDestOdo(d: Float) {
        if (!java.lang.Float.isNaN(d)) {
            val settings = getSharedPreferences(MainActivity.PREFERENCES_FILE, 0)
            val editor = settings.edit()
            editor.putFloat("destOdo", d)
            editor.apply()
            destOdo = d
            displayDistToDest()
        }
    }

    private fun getDestOdo() {
        val settings = getSharedPreferences(MainActivity.PREFERENCES_FILE, 0)
        destOdo = 0f
        try {
            destOdo = settings.getFloat("destOdo", 0f)
        } catch (e: ClassCastException) {
            // This happens when an old integer value is in the pref file
            destOdo = settings.getInt("destOdo", 0).toFloat()
        }
        displayDistToDest()
    }

    private fun displayDistToDest(distance1: Int, distance2: Int) {
        var tv: TextView
        tv = findViewById<TextView>(R.id.textDistToDest)
        tv.text = distance1.toString()
        tv = findViewById<TextView>(R.id.textDistAVailAtDest)
        tv.text = distance2.toString()
    }

    private fun displayDistToDest() {
        var tv: TextView
        tv = findViewById<TextView>(R.id.textDistToDest)
        tv.text = "-"
        tv = findViewById<TextView>(R.id.textDistAVailAtDest)
        tv.text = "-"
    }

    private fun setSavedTripStart() {
        if (!java.lang.Float.isNaN(odo) && odo != 0f && !java.lang.Float.isNaN(tripBdistance) && tripBdistance != -1f && !java.lang.Float.isNaN(tripBenergy) &&
            tripBenergy != -1f
        ) {
            savedTripStart = odo - tripBdistance
            startBdistance = tripBdistance
            startBenergy = tripBenergy
            val settings = getSharedPreferences(MainActivity.PREFERENCES_FILE, 0)
            val editor = settings.edit()
            editor.putFloat("savedTripStart", savedTripStart)
            editor.putFloat("startBdistance", startBdistance)
            editor.putFloat("startBenergy", startBenergy)
            editor.apply()
            displayTripData()
            // } else {
            //    MainActivity.toast(MainActivity.TOAST_NONE, "Could not reset Trip Consumption yet");
        }
    }

    private fun getSavedTripStart() {
        val settings = getSharedPreferences(MainActivity.PREFERENCES_FILE, 0)
        try {
            savedTripStart = settings.getFloat("savedTripStart", 0f)
            startBdistance = settings.getFloat("startBdistance", 0f)
            startBenergy = settings.getFloat("startBenergy", 0f)
        } catch (e: ClassCastException) {
            // do nothing, too unimportant to try getInt
        }
    }

    private fun displayTripData() {
        var tv = findViewById<TextView>(R.id.textTripConsumption)
        if ((odo - tripBdistance - 1) > savedTripStart) {
            tv.text = MainActivity.getStringSingle(string.default_Reset)
            tv = findViewById<TextView>(R.id.textTripDistance)
            tv.text = ""
            tv = findViewById<TextView>(R.id.textTripEnergy)
            tv.text = ""
        } else if (tripEnergy <= 0 || tripDistance <= 0) {
            tv.text = "..."
            tv = findViewById<TextView>(R.id.textTripDistance)
            tv.text = "..."
            tv = findViewById<TextView>(R.id.textTripEnergy)
            tv.text = "..."
        } else {
            tv.text =
                String.format(
                    Locale.getDefault(),
                    "%.1f",
                    if (MainActivity.milesMode) {
                        (tripDistance / tripEnergy).toDouble()
                    } else {
                        (
                            tripEnergy * 100.0 /
                                tripDistance
                            )
                    },
                )
            tv = findViewById<TextView>(R.id.textTripDistance)
            tv.text = String.format(Locale.getDefault(), "%.1f", tripDistance)
            tv = findViewById<TextView>(R.id.textTripEnergy)
            tv.text = String.format(Locale.getDefault(), "%.1f", tripEnergy)
        }
    }

    // This is the event fired as soon as this the registered fields are
    // getting updated by the corresponding reader class.
    override fun onFieldUpdateEvent(field: Field) {
        // the update has to be done in a separate thread
        // otherwise the UI will not be repainted
        runOnUiThread(object : Runnable {
            override fun run() {
                val fieldId = field.sID
                var tv: TextView? = null
                val pb: ProgressBar?

                // get the text field
                when (fieldId) {
                    Sid.SoC -> tv = findViewById<TextView?>(R.id.textSOC)

                    Sid.Pedal -> {
                        pb = findViewById<ProgressBar?>(R.id.pedalBar)
                        pb?.progress = field.getValue().toInt()
                    }

                    Sid.TotalPositiveTorque -> {
                        pb = findViewById<ProgressBar?>(R.id.MeanEffectiveAccTorque)
                        pb?.progress = field.getValue().toInt() // --> translate from motor torque to wheel torque
                    }

                    Sid.EVC_Odometer -> {
                        odo = field.getValue().toFloat()
                        tv = null
                    }

                    Sid.TripMeterB -> {
                        tripBdistance = field.getValue().toFloat()
                        tripDistance = tripBdistance - startBdistance
                        displayTripData()
                        tv = null
                    }

                    Sid.TripEnergyB -> {
                        tripBenergy = field.getValue().toFloat()
                        tripEnergy = tripBenergy - startBenergy
                        displayTripData()
                        tv = null
                    }

                    Sid.MaxCharge -> tv = findViewById<TextView?>(R.id.text_max_charge)

                    Sid.RealSpeed -> {
                        realSpeed = field.getValue()
                        tv = findViewById<TextView?>(R.id.textRealSpeed)
                    }

                    Sid.DcPowerOut -> {
                        val dcPwr = field.getValue()
                        tv = findViewById<TextView?>(R.id.textConsumption)
                        if (!MainActivity.milesMode && realSpeed > 5) {
                            tv?.text = String.format(Locale.getDefault(), "%.1f", 100.0 * dcPwr / realSpeed)
                        } else if (MainActivity.milesMode && dcPwr != 0.0) {
                            // real speed has already been returned in miles, so no conversions should be done
                            tv?.text = String.format(Locale.getDefault(), "%.2f", realSpeed / dcPwr)
                        } else {
                            tv?.text = "-"
                        }
                        tv = null
                    }

                    Sid.RangeEstimate -> {
                        // int rangeInBat = (int) Utils.kmOrMiles(field.getValue());
                        val rangeInBat = field.getValue().toInt()
                        if (rangeInBat > 0 && odo > 0 && destOdo > 0) { // we update only if there are no weird values
                            if (destOdo > odo) {
                                displayDistToDest((destOdo - odo).toInt(), (rangeInBat - destOdo + odo).toInt())
                            } else {
                                displayDistToDest(0, 0)
                            }
                        } else {
                            displayDistToDest()
                        }
                        tv = null
                    }

                    Sid.TotalPotentialResistiveWheelsTorque -> {
                        val tprwt = -(field.getValue().toInt())
                        pb = findViewById<ProgressBar?>(R.id.MaxBrakeTorque)
                        if (pb != null) pb.progress = if (tprwt < 2047) tprwt else 10
                        tv = null // findViewById(R.id.textTPRWT);
                    }

                    Sid.TotalNegativeTorque -> {
                        pb = findViewById<ProgressBar?>(R.id.pb_driver_torque_request)
                        if (pb != null) pb.progress = field.getValue().toInt()
                        tv = null
                    }
                }
                // set regular new content, all exeptions handled above
                if (tv != null) {
                    tv.text = String.format(Locale.getDefault(), "%.1f", field.getValue())
                }
            }
        })
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        // Inflate the menu; this adds items to the action bar if it is present. This menu
        // is another way to set the distance
        mOptionsMenu = menu
        menuInflater.inflate(R.menu.menu_driving, menu)
        MainActivity.getInstance().setBluetoothMenuItem(menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        val id = item.itemId

        if (id == R.id.action_setDistanceToDestination) {
            setDistanceToDestination()
            return true
        } else if (id == R.id.action_resetTripConsumption) {
            setSavedTripStart()
            return true
        }

        return super.onOptionsItemSelected(item)
    }
}
