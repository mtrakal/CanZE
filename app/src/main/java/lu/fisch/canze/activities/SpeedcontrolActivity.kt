package lu.fisch.canze.activities

import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.R
import lu.fisch.canze.R.string
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.database.CanzeDataSource.Companion.getInstance
import lu.fisch.canze.interfaces.DebugListener
import lu.fisch.canze.interfaces.FieldListener

class SpeedcontrolActivity : CanzeActivity(), FieldListener, DebugListener {
    private var timeStart: Long = 0
    private var timeLast: Long = 0
    private var distanceStart = 0.0
    private var distanceEnd = 0.0
    private var distanceLast = 0.0
    private var distanceInterpolated = 0.0
    private var speed = 0.0
    private var go = false
    private val km: String = MainActivity.getStringSingle(string.unit_Km)
    private val mi: String = MainActivity.getStringSingle(string.unit_Mi)
    private val kmh: String = MainActivity.getStringSingle(string.unit_SpeedKm)
    private val mih: String = MainActivity.getStringSingle(string.unit_SpeedMi)
    private val speedformat = "%.0f" // feel free to change back. Experiment to make less jumpy
    private val sdf = SimpleDateFormat(MainActivity.getStringSingle(string.format_YMDHM), Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_speedcontrol)

        val oc: View.OnClickListener = object : View.OnClickListener {
            override fun onClick(v: View?) {
                // reset
                timeStart = 0
                distanceLast = 0.0
                go = true

                var tv = findViewById<TextView>(R.id.speed)
                var speedNow = tv.getText()
                tv.setText("...")
                if (speedNow != "-" && speedNow != "...") {
                    tv = findViewById<TextView>(R.id.textLog)
                    speedNow = sdf.format(Calendar.getInstance().getTime()) + ": " + speedNow + (if (MainActivity.milesMode) mih else kmh) + "\n" + tv.getText()
                    tv.setText(speedNow)
                }

                tv = findViewById<TextView>(R.id.unit)
                tv.setText(if (MainActivity.milesMode) mih else kmh)
            }
        }

        // allow to click on any
        //findViewById(R.id.speed).setOnClickListener(oc);
        //findViewById(R.id.title).setOnClickListener(oc);
        //findViewById(R.id.unit).setOnClickListener(oc);
        findViewById<View>(R.id.screen)?.setOnClickListener(oc)
    }

    override fun initListeners() {
        MainActivity.getInstance().setDebugListener(this)
        addField(Sid.TripMeterB, 100)
        addField(Sid.RealSpeed, 100)
    }

    override fun onFieldUpdateEvent(field: Field) {
        // the update has to be done in a separate thread
        // otherwise the UI will not be repainted
        runOnUiThread(object : Runnable {
            override fun run() {
                val fieldId = field.sID

                when (fieldId) {
                    Sid.RealSpeed -> speed = field.getValue()
                    Sid.TripMeterB -> {
                        distanceEnd = field.getValue()
                        val timeEnd = System.currentTimeMillis()
                        // if starting time has been set
                        if (go) {
                            var tv: TextView?
                            // speed measuring has been started normally
                            if (timeStart != 0L) {
                                var speedCalc = 0.0

                                // only update if distance changed ...
                                if (distanceLast != distanceEnd) {
                                    distanceInterpolated = distanceEnd
                                    // calculate avg speed
                                    val speed = ((distanceEnd - distanceStart) * 3600000.0) / (timeEnd - timeStart)
                                    // show it
                                    tv = findViewById<TextView?>(R.id.speed)
                                    if (tv != null) tv.setText(String.format(Locale.getDefault(), speedformat, speed))
                                } else  // interpolate distance using the speed
                                {
                                    // get difference in distance
                                    val distanceDelta = speed * (timeEnd - timeLast) / 3600000.0
                                    // add it to the last interpolated distance
                                    distanceInterpolated += distanceDelta

                                    // at least 100m should have been driven in order to
                                    // avoid "jumping" values
                                    if (distanceEnd - distanceStart > 0.1) {
                                        // calculate avg speed
                                        speedCalc = ((distanceInterpolated - distanceStart) * 3600000.0) / (timeEnd - timeStart)
                                        // show it
                                        tv = findViewById<TextView?>(R.id.speed)
                                        if (tv != null) tv.setText(String.format(Locale.getDefault(), speedformat, speedCalc))
                                    }
                                }

                                // clear the clutter
                                if (BuildConfig.BRANCH != "master") {
                                    tv = findViewById<TextView?>(R.id.textDetails)
                                    tv?.setText(
                                        String.format(
                                            Locale.getDefault(),
                                            "Distance:%.2f%s - Time:%s > %s = %s - Speed:%.2f%s - SpeedCalc:%.2f%s - SDK:%s",
                                            distanceEnd - distanceStart, if (MainActivity.milesMode) mi else km,
                                            timeToStr(timeStart), timeToStr(timeEnd), timeToStr(timeEnd - timeStart),
                                            speed, if (MainActivity.milesMode) mih else kmh,
                                            speedCalc, if (MainActivity.milesMode) mih else kmh,
                                            Build.VERSION.SDK_INT
                                        )
                                    )
                                } else {
                                    // added to remove "waiting for second value" when on master branch
                                    tv = findViewById<TextView?>(R.id.textDetails)
                                    tv?.setText("")
                                }

                                distanceLast = distanceEnd
                                timeLast = timeEnd
                            } else if (distanceLast == 0.0) {
                                // do nothing ...
                                tv = findViewById<TextView?>(R.id.textDetails)
                                tv?.setText(string.message_gotfirst)
                                distanceLast = distanceEnd
                            } else if (distanceLast != distanceEnd) {
                                // set starting distance as long as starting time is not set
                                distanceStart = distanceEnd
                                distanceLast = distanceEnd
                                distanceInterpolated = distanceEnd
                                // set start time
                                timeStart = timeEnd
                                timeLast = timeEnd
                                tv = findViewById<TextView?>(R.id.textDetails)
                                tv?.setText(string.message_gotsecond)
                            } else {
                                tv = findViewById<TextView?>(R.id.textDetails)
                                tv?.setText(string.message_waitsecond)
                            }
                        }
                    }
                }
            }
        })
    }

    fun timeToStr(time: Long): String {
        var time = time
        var r = ""

        time = time / 1000

        val h = time / 3600
        val m = (time % 3600) / 60
        val s = (time % 60)

        if (h < 10) r += "0"
        r += h
        r += ":"
        if (m < 10) r += "0"
        r += m
        r += ":"
        if (s < 10) r += "0"
        r += s

        return r
    }
}
