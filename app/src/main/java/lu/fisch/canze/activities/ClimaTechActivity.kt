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

package lu.fisch.canze.activities;

import android.os.Bundle;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import lu.fisch.canze.R;
import lu.fisch.canze.classes.Sid;
import lu.fisch.canze.actors.Field;
import lu.fisch.canze.interfaces.DebugListener;
import lu.fisch.canze.interfaces.FieldListener;

// If you want to monitor changes, you must add a FieldListener to the fields.
// For the simple activity, the easiest way is to implement it in the actitviy itself.
public class ClimaTechActivity extends CanzeActivity implements FieldListener, DebugListener {
    
    private final String[] cooling_Status = MainActivity.getStringList(R.array.list_CoolingStatus);
    private final String[] conditioning_Status = MainActivity.getStringList (MainActivity.isPh2() ? R.array.list_ConditioningStatusPh2
                                                                                                  : R.array.list_ConditioningStatus);
    private final String[] climate_Status = MainActivity.getStringList(MainActivity.isPh2() ? R.array.list_ClimateStatusPh2
                                                                                            : R.array.list_ClimateStatus);
    private final String[] ptc_Relay = MainActivity.getStringList(R.array.list_PtcRelay);

    // Dacia Spring: field -> text view. Status fields carry their value list in the CSV.
    private static final String SPRING_SETPOINT = "800.6105.24";
    private final Map<String, Integer> springViews = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(MainActivity.isSpring() ? R.layout.activity_climatech_spring : R.layout.activity_climatech);
    }

    protected void initListeners() {
        MainActivity.getInstance().setDebugListener(this);
        if (MainActivity.isSpring()) {
            initSpringListeners();
            return;
        }
        //if (MainActivity.isZOE()) {
            addField(Sid.EngineFanSpeed, 0);
            // addListener(Sid.ChargingPower);
            addField(Sid.HvCoolingState, 0);
            addField(Sid.HvEvaporationTemp, 10000);
            addField(Sid.Pressure, 1000);
            addField(Sid.BatteryConditioningMode, 0);
            addField(Sid.ClimaLoopMode, 0);
            //addField(Sid.PtcRelay1, 1000);
            //addField(Sid.PtcRelay2, 1000);
            //addField(Sid.PtcRelay3, 1000);
        //}

        TextView tv = findViewById(R.id.textLabel_climatePower);
        if (MainActivity.isPh2()) {
            addField(Sid.ThermalComfortPower, 0);
            tv.setText(getResources().getString(R.string.label_ThermalComfortPower));
        } else {
            addField(Sid.DcPowerOut, 0);
            tv.setText(getResources().getString(R.string.label_DcPwr));
        }
    }

    private void initSpringListeners() {
        springViews.clear();
        springViews.put(Sid.DcPowerOut, R.id.text_ClimatePower);
        springViews.put(Sid.ClimBlowerSpeed, R.id.text_ClimBlowerSpeed);
        springViews.put(Sid.ClimACConsumption, R.id.text_ClimACConsumption);
        springViews.put(Sid.ClimACCompressorState, R.id.text_ClimACCompressorState);
        springViews.put(Sid.ClimACCompressorAuth, R.id.text_ClimACCompressorAuth);
        springViews.put(Sid.ClimACCompressorRPM, R.id.text_ClimACCompressorRPM);
        springViews.put(Sid.ClimACCompressorVoltage, R.id.text_ClimACCompressorVoltage);
        springViews.put(Sid.ClimACCompressorTemp, R.id.text_ClimACCompressorTemp);
        springViews.put(Sid.ClimACCompressorError, R.id.text_ClimACCompressorError);
        springViews.put(Sid.ClimACCompressorInterlock, R.id.text_ClimACCompressorInterlock);
        springViews.put(Sid.FreonPressure, R.id.text_FreonPressure);
        springViews.put(Sid.BCBWaterTemp, R.id.text_BCBWaterTemp);
        springViews.put(Sid.BCBInternalTemp, R.id.text_BCBInternalTemp);
        springViews.put(Sid.HeatWaterTemp, R.id.text_HeatWaterTemp);
        springViews.put(SPRING_SETPOINT, R.id.text_ClimSetpoint);
        springViews.put(Sid.FanCabinStatus, R.id.text_FanCabinStatus);
        springViews.put(Sid.ETSState, R.id.text_ETSState);
        springViews.put(Sid.FanActivation, R.id.text_FanActivation);
        springViews.put(Sid.EngineFanSpeedCounter, R.id.text_EngineFanSpeedCounter);
        for (String sid : springViews.keySet()) {
            addField(sid, 2000);
        }
    }

    private void showSpringField(Field field) {
        Integer viewId = springViews.get(field.getSID());
        if (viewId == null) return;
        TextView tv = findViewById(viewId);
        if (tv == null) return;
        double value = field.getValue();
        if (Double.isNaN(value)) {
            tv.setText(R.string.default_Dash);
        } else if (field.isList()) {
            // list entries look like "1:Enable"
            String text = field.getListValue();
            int colon = text.indexOf(':');
            tv.setText(colon >= 0 ? text.substring(colon + 1) : text);
        } else {
            tv.setText(String.format(Locale.getDefault(), "%." + field.getDecimals() + "f", value));
        }
    }


    // This is the event fired as soon as this the registered fields are
    // getting updated by the corresponding reader class.
    @Override
    public void onFieldUpdateEvent(final Field field) {
        // the update has to be done in a separate thread
        // otherwise the UI will not be repainted
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (MainActivity.isSpring()) {
                    showSpringField(field);
                    return;
                }
                String fieldId = field.getSID();
                TextView tv = null;
                int value;

                // get the text field
                switch (fieldId) {

                    case Sid.EngineFanSpeed:
                        tv = findViewById(R.id.text_EFS);
                        break;
                    case Sid.DcPowerOut:
                        tv = findViewById(R.id.text_ClimatePower);
                        break;
                    // case Sid.ChargingPower:
                    //     tv = (TextView) findViewById(R.id.text_CPO);
                    //     break;
                    case Sid.HvCoolingState:
                        value = (int) field.getValue();
                        tv = findViewById(R.id.text_HCS);
                        if (tv != null && cooling_Status != null && value >= 0 && value < cooling_Status.length)
                            tv.setText(cooling_Status[value]);
                        tv = null;
                        break;
                    case Sid.HvEvaporationTemp:
                        tv = findViewById(R.id.text_HET);
                        break;
                    case Sid.Pressure:
                        tv = findViewById(R.id.text_PRE);
                        break;
                    case Sid.BatteryConditioningMode:
                        value = (int) field.getValue();
                        tv = findViewById(R.id.text_HCM);
                        if (tv != null && conditioning_Status != null && value >= 0 && value < conditioning_Status.length)
                            tv.setText(conditioning_Status[value]);
                        tv = null;
                        break;
                    case Sid.ClimaLoopMode:
                        value = (int) field.getValue();
                        tv = findViewById(R.id.text_CLM);
                        if (tv != null && climate_Status != null && value >= 0 && value < climate_Status.length)
                            tv.setText(climate_Status[value]);
                        tv = null;
                        break;
                    case Sid.ThermalComfortPower:
                         tv = findViewById(R.id.text_ClimatePower);
                         break;
                    //case Sid.PtcRelay1:
                    //    value = (int) field.getValue();
                    //    tv = findViewById(R.id.text_PTC1);
                    //    if (tv != null && ptc_Relay != null && value >= 0 && value < ptc_Relay.length)
                    //        tv.setText(ptc_Relay[value]);
                    //    tv = null;
                    //    break;
                    //case Sid.PtcRelay2:
                    //    value = (int) field.getValue();
                    //    tv = findViewById(R.id.text_PTC2);
                    //    if (tv != null && ptc_Relay != null && value >= 0 && value < ptc_Relay.length)
                    //        tv.setText(ptc_Relay[value]);
                    //    tv = null;
                    //    break;
                    //case Sid.PtcRelay3:
                    //    value = (int) field.getValue();
                    //    tv = findViewById(R.id.text_PTC3);
                    //    if (tv != null && ptc_Relay != null && value >= 0 && value < ptc_Relay.length)
                    //        tv.setText(ptc_Relay[value]);
                    //    tv = null;
                    //    break;

                }
                // set regular new content, all exeptions handled above
                if (tv != null) {
                    tv.setText(String.format(Locale.getDefault(), "%.1f", field.getValue()));
                }

                //tv = (TextView) findViewById(R.id.textDebug);
                //tv.setText(fieldId);
            }
        });

    }

}