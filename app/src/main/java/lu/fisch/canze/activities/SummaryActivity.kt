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
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import lu.fisch.canze.R;
import lu.fisch.canze.actors.Field;
import lu.fisch.canze.classes.Sid;
import lu.fisch.canze.interfaces.DebugListener;
import lu.fisch.canze.interfaces.FieldListener;

/**
 * One screen with the most useful values. Idea from the CanZE+ fork (Dacia Spring support).
 * Only rows whose field exists for the selected car are shown; a row may name several SIDs,
 * the first one the car knows is used (e.g. the odometer comes from the cluster on the Spring
 * and from the EVC on the ZOE).
 */
public class SummaryActivity extends CanzeActivity implements FieldListener, DebugListener {

    private static final int INTERVAL = 5000;
    private static final String OUTSIDE_TEMP_HVAC = "764.6143.110";

    private static final class Row {
        final int label;
        final String[] sids;
        final boolean withUnit;
        TextView value;

        Row(int label, boolean withUnit, String... sids) {
            this.label = label;
            this.withUnit = withUnit;
            this.sids = sids;
        }
    }

    private final Row[] rows = {
            new Row(R.string.label_UserSOC, false, Sid.UserSoC),
            new Row(R.string.label_RealSoC, false, Sid.RealSoC),
            new Row(R.string.label_HVSoC, false, Sid.HVSoC),
            new Row(R.string.label_AvEner, false, Sid.AvailableEnergy),
            new Row(R.string.label_Range, true, Sid.RangeEstimate),
            new Row(R.string.label_SOH, false, Sid.SOHAvg, Sid.SOH),
            new Row(R.string.label_HvTemp, false, Sid.HvTemp),
            new Row(R.string.label_Speed, true, Sid.RealSpeed),
            new Row(R.string.label_DcPwr, false, Sid.DcPowerOut),
            new Row(R.string.label_TripDistance, true, Sid.TripMeterB),
            new Row(R.string.label_TripEnergy, false, Sid.TripEnergyB),
            new Row(R.string.label_TripConsumption, true), // computed from the two rows above
            new Row(R.string.label_Odometer, true, Sid.RealOdometer, Sid.EVC_Odometer),
            new Row(R.string.label_OutsideTemp, false, Sid.ExternalTemp, OUTSIDE_TEMP_HVAC),
    };
    private final Map<String, Row> rowsBySid = new HashMap<>();
    private Row tripConsumption;
    private double tripDistance = Double.NaN;
    private double tripEnergy = Double.NaN;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_summary);
    }

    @Override
    protected void initListeners() {
        MainActivity.getInstance().setDebugListener(this);
        TableLayout table = findViewById(R.id.tableSummary);
        table.removeAllViews();
        rowsBySid.clear();
        tripConsumption = null;
        tripDistance = Double.NaN;
        tripEnergy = Double.NaN;

        for (Row row : rows) {
            if (row.label == R.string.label_TripConsumption) {
                if (rowsBySid.containsKey(Sid.TripMeterB) && rowsBySid.containsKey(Sid.TripEnergyB)) {
                    row.value = addRow(table, row.label);
                    tripConsumption = row;
                }
                continue;
            }
            String sid = firstKnownSid(row.sids);
            if (sid == null) continue;
            row.value = addRow(table, row.label);
            rowsBySid.put(sid, row);
            addField(sid, INTERVAL);
        }
    }

    private static String firstKnownSid(String[] sids) {
        for (String sid : sids) {
            if (MainActivity.fields.getBySID(sid) != null) return sid;
        }
        return null;
    }

    private TextView addRow(TableLayout table, int label) {
        TableRow tableRow = new TableRow(this);
        int padding = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 4, getResources().getDisplayMetrics());
        tableRow.setPadding(0, padding, 0, padding);

        TextView labelView = new TextView(this);
        labelView.setText(label);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tableRow.addView(labelView);

        TextView valueView = new TextView(this);
        valueView.setText(R.string.default_Dash);
        valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        valueView.setGravity(Gravity.END);
        valueView.setPadding(padding * 4, 0, 0, 0);
        tableRow.addView(valueView);

        table.addView(tableRow);
        return valueView;
    }

    @Override
    public void onFieldUpdateEvent(final Field field) {
        runOnUiThread(() -> {
            Row row = rowsBySid.get(field.getSID());
            if (row == null || row.value == null) return;
            double value = field.getValue();

            if (field.getSID().equals(Sid.TripMeterB)) tripDistance = value;
            if (field.getSID().equals(Sid.TripEnergyB)) tripEnergy = value;

            if (Double.isNaN(value) || (field.getSID().equals(Sid.RangeEstimate) && value >= 1023)) {
                row.value.setText(R.string.default_Dash); // 1023 = range not available
            } else {
                int decimals = field.getSID().equals(Sid.RealOdometer) || field.getSID().equals(Sid.EVC_Odometer) ? 0 : 1;
                String text = String.format(Locale.getDefault(), "%." + decimals + "f", value);
                row.value.setText(row.withUnit ? text + " " + field.getUnit() : text);
            }
            updateTripConsumption();
        });
    }

    private void updateTripConsumption() {
        if (tripConsumption == null || tripConsumption.value == null) return;
        if (!(tripDistance > 0) || !(tripEnergy > 0)) {
            tripConsumption.value.setText(R.string.default_Dash);
        } else if (MainActivity.milesMode) {
            // trip distance is already converted to miles
            tripConsumption.value.setText(String.format(Locale.getDefault(), "%.1f mi/kWh", tripDistance / tripEnergy));
        } else {
            tripConsumption.value.setText(String.format(Locale.getDefault(), "%.1f kWh/100 km", tripEnergy * 100 / tripDistance));
        }
    }
}
