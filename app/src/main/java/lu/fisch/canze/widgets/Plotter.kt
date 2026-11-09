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
package lu.fisch.canze.widgets

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.Crashlytics
import lu.fisch.canze.database.CanzeDataSource
import lu.fisch.canze.interfaces.DrawSurfaceInterface

/**
 *
 * @author robertfisch
 */
open class Plotter : Drawable {
    protected var values: ArrayList<Double?> = ArrayList<Double?>()

    // protected ArrayList<Double> minValues = new ArrayList<>();
    // protected ArrayList<Double> maxValues = new ArrayList<>();
    // own list (shadowed Drawable.sids in Java): the order is the index into values
    protected var plotSids: ArrayList<String?> = ArrayList<String?>()

    constructor() : super()

    constructor(x: Int, y: Int, width: Int, height: Int) {
        this.x = x
        this.y = y
        this.width = width
        this.height = height
        // test
    }

    constructor(drawSurface: DrawSurfaceInterface?, x: Int, y: Int, width: Int, height: Int) {
        this.drawSurface = drawSurface
        this.x = x
        this.y = y
        this.width = width
        this.height = height
    }

    /** A copy of the plotted values (field updates and the database load change them meanwhile). */
    fun valuesSnapshot(): List<Double?> = synchronized(values) { ArrayList(values) }

    fun setValue(index: Int, value: Double) {
        // synchronized as loadValuesFromDatabase can be running
        synchronized(values) {
            try {
                values.set(index, value)
            } catch (e: IndexOutOfBoundsException) {
                Crashlytics.logException(e)
                // Bail out. Based on Play Console Crash Report
            }
        }
    }

    override fun onFieldUpdateEvent(field: Field) {
        // only take data fofr valid cars
        // AppLog.d("Plotter: "+field.getSID()+" --> "+field.getValue());
        // AppLog.d("Car = "+MainActivity.car+" / "+field.getCar()+" / "+field.isCar(MainActivity.car));

        if (field.isCar(MainActivity.car)) {
            val sid = field.sID

            // AppLog.d("!! Plotter: "+sid+" --> "+field.getValue());
            val index = plotSids.indexOf(sid)
            if (index == -1) {
                values.add(field.getValue())
                plotSids.add(sid)

                // minValues.add(CanzeDataSource.getInstance().getMin(sid));
                // maxValues.add(CanzeDataSource.getInstance().getMax(sid));
            } else {
                setValue(index, field.getValue())
            }
            // only repaint if the last field has been updated
            // if(index==plotSids.size()-1)
            super.onFieldUpdateEvent(field)
        }
    }

    /* --------------------------------
     * Serialization
     \ ------------------------------ */
    override fun loadValuesFromDatabase() {
        super.loadValuesFromDatabase()

        // since this code is called in a separate thread (see WidgetView.SurfaceCreated) we need
        // to synchronize "values"
        synchronized(values) {
            values.clear()
            // maxValues.clear();
            // minValues.clear();
            for (s in plotSids.indices) {
                val sid = plotSids.get(s)
                values.add((CanzeDataSource.instance?.getLast(sid) ?: Double.NaN))
                // maxValues.add(CanzeDataSource.getInstance().getMax(sid));
                // minValues.add(CanzeDataSource.getInstance().getMin(sid));
            }
        }
    }

    override fun dataToJson(): String {
        val gson = Gson()
        val data = ArrayList<ArrayList<Double?>?>()
        data.add(values.clone() as ArrayList<Double?>)
        // data.add((ArrayList<Double>) minValues.clone());
        // data.add((ArrayList<Double>) maxValues.clone());
        return gson.toJson(data)
    }

    override fun dataFromJson(json: String?) {
        val gson = Gson()
        val fooType = object : TypeToken<ArrayList<ArrayList<Double?>?>?>() {}.type

        val data = gson.fromJson<ArrayList<ArrayList<Double?>>>(json, fooType)
        values = data.get(0)
        // minValues=data.get(1);
        // maxValues=data.get(2);
    } // unused and faulty anyway as the size of plotSids and values may now divert
    // public void setValues(ArrayList<Double> values)
    // {
    //    this.values     = values;
    // }
}
