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
package lu.fisch.canze.fragments

import android.content.Intent
import android.os.Bundle
import android.text.Html
import android.text.method.LinkMovementMethod
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.google.gson.JsonParser
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.R
import lu.fisch.canze.activities.BatteryActivity
import lu.fisch.canze.activities.BrakingActivity
import lu.fisch.canze.activities.ChargingActivity
import lu.fisch.canze.activities.ClimaTechActivity
import lu.fisch.canze.activities.ConsumptionActivity
import lu.fisch.canze.activities.DrivingActivity
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.activities.SpeedcontrolActivity
import lu.fisch.canze.activities.SummaryActivity
import lu.fisch.canze.ui.navigation.ScreenIntents

class MainFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        // Inflate the layout for this fragment

        // For a bundle, the app might have been installed by users of rooted devices without the
        // proper "sub-APKs", which will make it crash on not found resources when inflating the
        // screen. We try to catch that here without using any resource.

        try {
            val view = inflater.inflate(R.layout.fragment_main, container, false)

            activateButton(view, R.id.buttonConsumption, ConsumptionActivity::class.java)
            activateButton(view, R.id.buttonChargingActivity, ChargingActivity::class.java)

            activateButton(view, R.id.buttonBattery, BatteryActivity::class.java)
            activateButton(view, R.id.buttonDrivingActivity, DrivingActivity::class.java)

            activateButton(view, R.id.buttonClimaTech, ClimaTechActivity::class.java)
            activateButton(view, R.id.buttonBraking, BrakingActivity::class.java)

            activateButton(view, R.id.buttonSummary, SummaryActivity::class.java)
            activateButton(view, R.id.buttonSpeed, SpeedcontrolActivity::class.java)

            getNews(view)
            return view
        } catch (e: Exception) {
            MainActivity.toast(MainActivity.TOAST_NONE.toInt(), "Please install from the play store")
            MainActivity.getInstance().finish()
            System.exit(0)
        }

        return null
    }

    private fun activateButton(view: View, buttonId: Int, activityClass: Class<*>?) {
        val button = view.findViewById<Button>(buttonId)
        button.setOnClickListener(object : View.OnClickListener {
            override fun onClick(v: View?) {
                if (!MainActivity.isSafe) return
                if (MainActivity.device == null) {
                    MainActivity.toast(MainActivity.TOAST_NONE.toInt(), R.string.toast_AdjustSettings)
                    return
                }
                MainActivity.getInstance().leaveBluetoothOn = true
                val intent = ScreenIntents.forActivity(MainActivity.getInstance(), activityClass)
                this@MainFragment.startActivityForResult(intent, MainActivity.LEAVE_BLUETOOTH_ON)
            }
        })
    }

    private fun getNews(view: View) {
        if (firstRun) {
            (
                Thread(object : Runnable {
                    override fun run() {
                        try {
                            val url = URL("https://raw.githubusercontent.com/fesch/CanZE/Development/NEWS.json")
                            val urlConnection = url.openConnection() as HttpURLConnection?
                            if (urlConnection == null) return
                            try {
                                urlConnection.connectTimeout = 10000
                                val ips = urlConnection.getInputStream()
                                val `in` = BufferedInputStream(ips)
                                val reader = BufferedReader(InputStreamReader(`in`))
                                val stringBuilder = StringBuilder(200)
                                while ((reader.readLine().also { msg = it }) != null) {
                                    // MainActivity.debug("ELM327Http: httpGet append " + st);
                                    stringBuilder.append(msg)
                                }

                                val jsonElement = JsonParser.parseString(stringBuilder.toString())
                                msg = ""
                                val version = jsonElement.getAsJsonObject().get("version").asInt
                                msg = jsonElement.getAsJsonObject().get("news").asString
                                isHtml = msg?.contains("<") == true
                                if (version > BuildConfig.VERSION_CODE) {
                                    if (isHtml) {
                                        msg = "<p>Please upgrade CanZE</p>" + msg
                                    } else {
                                        msg = "Please upgrade CanZE\n\n" + msg
                                    }
                                }
                            } catch (e: Exception) {
                                // ignore offline situation
                            } finally {
                                urlConnection.disconnect()
                            }
                        } catch (e: Exception) {
                            // ignore offline situation
                        }
                        displayNews(view)
                    }
                })
                ).start()
            firstRun = false
        } else {
            displayNews(view)
        }
    }

    private fun displayNews(view: View) {
        if (msg == null || "" == msg) return
        val fa = activity
        if (fa == null) return
        fa.runOnUiThread(object : Runnable {
            override fun run() {
                val tv = view.findViewById<TextView>(R.id.textNews)
                tv.visibility = View.VISIBLE
                if (isHtml) {
                    tv.text = Html.fromHtml(msg)
                    tv.movementMethod = LinkMovementMethod.getInstance()
                } else {
                    tv.setText(msg)
                }
            }
        })
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        MainActivity.getInstance().onActivityResult(requestCode, resultCode, data)
    }

    companion object {
        private var firstRun = true
        private var msg: String? = ""
        private var isHtml = false
    }
}
