package lu.fisch.canze.activities

import android.os.Bundle
import android.widget.TextView
import java.util.Locale
import lu.fisch.canze.R
import lu.fisch.canze.actors.Battery
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

class PredictionActivity : CanzeActivity(), FieldListener, DebugListener {
    private val battery = Battery()

    private var car_soc = 5.0
    private var car_soh = 100.0
    private var car_bat_temp = 10.0
    private var car_charger_ac_power = 22.0
    private var car_status = 0
    private var charging_status = 0
    private var seconds_per_tick = 288 // time 100 iterations = 8 hours
    private var car_range_est = 1.0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_prediction)

        // initialize the battery model

        // set charger limit
        if (MainActivity.car == MainActivity.CAR_ZOE_R240.toInt() || MainActivity.car == MainActivity.CAR_ZOE_R90.toInt()) {
            battery.dcPowerLowerLimit = 1.0
            battery.dcPowerUpperLimit = 20.0
        }

        if (MainActivity.car == MainActivity.CAR_ZOE_Q90.toInt() || MainActivity.car == MainActivity.CAR_ZOE_R90.toInt()) {
            battery.setBatteryType(41)
        } else if (MainActivity.isSpring) {
            battery.setBatteryType(26)
        } else {
            battery.setBatteryType(22)
        }
    }

    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        addField(Sid.RangeEstimate, 10000) //0x08
        addField(Sid.AvailableChargingPower, 10000) //0x01
        addField(Sid.UserSoC, 10000) //0x02
        //addField(Sid.ChargingStatusDisplay, 10000);
        addField(Sid.AverageBatteryTemperature, 10000) //0x04
        addField(Sid.SOH, 10000) //0x20
    }

    // This is the event fired as soon as this the registered fields are
    // getting updated by the corresponding reader class.
    override fun onFieldUpdateEvent(field: Field) {
        val fieldId = field.sID
        val fieldVal = field.getValue()

        if (fieldVal.isNaN()) return
        // get the text field
        when (fieldId) {
            Sid.AvailableChargingPower -> {
                car_charger_ac_power = fieldVal
                car_status = car_status or 0x01
                if (car_charger_ac_power > 1) {
                    car_status = car_status or 0x10
                    charging_status = 1
                } else {
                    charging_status = 0
                }
            }

            Sid.UserSoC -> {
                car_soc = fieldVal
                car_status = car_status or 0x02
            }

            Sid.AverageBatteryTemperature -> {
                car_bat_temp = fieldVal
                car_status = car_status or 0x04
            }

            Sid.RangeEstimate -> {
                car_range_est = fieldVal
                car_status = car_status or 0x08
            }

            Sid.SOH -> {
                car_soh = fieldVal
                car_status = car_status or 0x20
            }
        }
        // display the debug values
        if (car_status == 0x3f) {
            //dropDebugMessage2 (String.format(Locale.getDefault(), "go %02X", car_status));
            runPrediction()
            car_status = 0
        } //else {

        //dropDebugMessage2 (String.format(Locale.getDefault(), ".. %02X", car_status));
        //}
    }

    private fun runPrediction() {
        updatePrediction("texttemp", "" + car_bat_temp.toInt() + "°C")
        updatePrediction("textsoc", car_soc.toInt().toString() + "%")
        // if there is no charging going on, erase all fields in the table
        if (charging_status == 0) {
            updatePrediction("textacpwr", "Not charging")
            var t = 10
            while (t <= 100) {
                updatePrediction("textTIM" + t, "00:00")
                updatePrediction("textSOC" + t, "-")
                updatePrediction("textRAN" + t, "-")
                updatePrediction("textPWR" + t, "-")
                t = t + 10
            }
            return
        }

        // set the battery object to an initial state equal to the real battery (
        battery.timeRunning = 0

        // set the State of Health
        battery.setStateOfHealth(car_soh)

        // set the internal battery temperature
        battery.setTemperature(car_bat_temp)

        // set the internal state of charge
        battery.stateOfChargePerc = car_soc

        // set the external maximum charger capacity
        updatePrediction("textacpwr", (((car_charger_ac_power * 10).toInt()) / 10).toString() + " kW")
        battery.setChargerPower(car_charger_ac_power)

        // now start iterating over time
        var iter_at_99 = 100 // tick when the battery is full
        for (t in 1..100) { // 100 ticks
            battery.iterateCharging(seconds_per_tick)
            val soc = battery.stateOfChargePerc
            // save the earliest tick when the battery is full
            if (soc >= 99 && t < iter_at_99) iter_at_99 = t
            // optimization
            if ((t % 10) == 0) {
                updatePrediction("textTIM" + t, "" + formatTime(battery.timeRunning))
                updatePrediction("textSOC" + t, "" + (soc.toInt()))
                if (car_soc > 0.0) updatePrediction("textRAN" + t, "" + ((car_range_est * soc / car_soc).toInt()))
                updatePrediction("textPWR" + t, String.format(Locale.getDefault(), "%.1f", battery.getDcPower()))
            }
        }

        // adjust the tick time if neccesary. Note that this is
        // effective on th next iteration
        if (iter_at_99 == 100 && seconds_per_tick < 288) {
            // if we were unable to go to 99% and below 8 hours, double tick step
            seconds_per_tick *= 2
        } else if (iter_at_99 > 50) {
            // if we were full after half the table size
            // do nothing
            //seconds_per_tick *= 1;
        } else if (iter_at_99 > 25 && seconds_per_tick > 18) {
            // if we were full after a quarter of the table size
            // and over half an hour, half the tick step
            seconds_per_tick /= 2
        } else if (seconds_per_tick > 18) {
            // if we were full before or equal a quarter of the table size
            // and over half an hour, quarter the tick step
            seconds_per_tick /= 4
        }
    }

    private fun updatePrediction(id: String?, msg: String?) {
        runOnUiThread(object : Runnable {
            override fun run() {
                val tv: TextView?
                tv = findViewById<TextView?>(getResources().getIdentifier(id, "id", getPackageName()))
                if (tv != null) {
                    tv.setText(msg)
                }
            }
        })
    }

    private fun formatTime(t: Int): String {
        // t is in seconds
        var t = t
        t /= 60
        // t is in minutes
        return "" + format2Digit(t / 60) + ":" + format2Digit(t % 60)
    }

    private fun format2Digit(t: Int): String {
        return ("00" + t).substring(if (t > 9) 2 else 1)
    } /*
    public void dropDebugMessage (final String msg) {}

    public void dropDebugMessage2 (final String msg) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                TextView tv = findViewById(R.id.textDebug);
                if (tv != null) tv.setText(msg);
            }
        });
    }
*/
}
