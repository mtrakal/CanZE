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
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.fragment.app.Fragment
import lu.fisch.canze.R
import lu.fisch.canze.activities.AllDataActivity
import lu.fisch.canze.activities.AuxBattTechActivity
import lu.fisch.canze.activities.ChargingGraphActivity
import lu.fisch.canze.activities.ChargingHistActivity
import lu.fisch.canze.activities.ChargingTechActivity
import lu.fisch.canze.activities.DtcActivity
import lu.fisch.canze.activities.ElmTestActivity
import lu.fisch.canze.activities.FirmwareActivity
import lu.fisch.canze.activities.HeatmapBatcompActivity
import lu.fisch.canze.activities.HeatmapCellvoltageActivity
import lu.fisch.canze.activities.LeakCurrentsActivity
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.activities.PredictionActivity
import lu.fisch.canze.activities.RangeActivity
import lu.fisch.canze.activities.TiresActivity
import lu.fisch.canze.ui.navigation.ScreenIntents


/**
 * A simple [Fragment] subclass.
 */
class TechnicalFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // Inflate the layout for this fragment
        val view = inflater.inflate(R.layout.fragment_technical, container, false)

        activateButton(view, R.id.buttonChargingTech, ChargingTechActivity::class.java)
        activateButton(view, R.id.buttonDtc, DtcActivity::class.java)

        activateButton(view, R.id.buttonChargingGraphs, ChargingGraphActivity::class.java)
        activateButton(view, R.id.buttonFirmware, FirmwareActivity::class.java)

        activateButton(view, R.id.buttonChargingPrediction, PredictionActivity::class.java)
        activateButton(view, R.id.buttonElmTest, ElmTestActivity::class.java)

        activateButton(view, R.id.buttonChargingHistory, ChargingHistActivity::class.java)
        activateButton(view, R.id.buttonAuxBatt, AuxBattTechActivity::class.java)

        activateButton(view, R.id.buttonLeakCurrents, LeakCurrentsActivity::class.java)
        activateButton(view, R.id.buttonTires, TiresActivity::class.java)

        activateButton(view, R.id.buttonHeatmapCellvoltage, HeatmapCellvoltageActivity::class.java)
        activateButton(view, R.id.buttonHeatmapBatcomp, HeatmapBatcompActivity::class.java)

        activateButton(view, R.id.buttonRange, RangeActivity::class.java)
        activateButton(view, R.id.buttonAllData, AllDataActivity::class.java)

        return view
    }

    private fun activateButton(view: View, buttonId: Int, activityClass: Class<*>?) {
        val button = view.findViewById<Button>(buttonId)
        if (MainActivity.isPh2 && buttonId == R.id.buttonTires) {
            button.visibility = View.INVISIBLE
            button.isEnabled = false
        } else {
            button.setOnClickListener(object : View.OnClickListener {
                override fun onClick(v: View?) {
                    if (!MainActivity.isSafe) return
                    if (MainActivity.device == null) {
                        MainActivity.toast(MainActivity.TOAST_NONE.toInt(), R.string.toast_AdjustSettings)
                        return
                    }
                    MainActivity.getInstance().leaveBluetoothOn = true
                    val intent = ScreenIntents.forActivity(MainActivity.getInstance(), activityClass)
                    this@TechnicalFragment.startActivityForResult(intent, MainActivity.LEAVE_BLUETOOTH_ON)
                }
            })
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        MainActivity.getInstance().onActivityResult(requestCode, resultCode, data)
    }
}
