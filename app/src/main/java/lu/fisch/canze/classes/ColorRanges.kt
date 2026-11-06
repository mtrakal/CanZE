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
package lu.fisch.canze.classes

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import lu.fisch.awt.Color
import lu.fisch.awt.Color.Companion.decode
import lu.fisch.canze.domain.logging.AppLog

/**
 * Created by robertfisch on 26.10.2015.
 */
class ColorRanges {
    private var colorRanges = ArrayList<ColorRange>()

    constructor()

    constructor(json: String?) {
        val gson = Gson()
        val tt = object : TypeToken<ArrayList<ColorRange?>?>() {}.type
        colorRanges = gson.fromJson<ArrayList<ColorRange>>(json, tt)
    }

    fun getColor(sid: String?, value: Double, defaultColor: Color?): Color? {
        for (i in colorRanges.indices) {
            val cr = colorRanges.get(i)
            if (cr.sid == sid && cr.isInside(value)) {
                return decode(cr.color!!)
            }
        }
        return defaultColor
    }

    /*
    public int[] getColors(String sid, boolean positive)
    {
        ArrayList<Integer> colors = new ArrayList<>();
        for(int i=0; i<colorRanges.size(); i++)
        {
            ColorRange colorRange = colorRanges.get(i);
            if (colorRange.sid.equals(sid) &&
                    (
                            (positive && (colorRange.to>0 || colorRange.from>0))
                                    ||
                                    (!positive && (colorRange.to<0 || colorRange.from<0))
                    ))
                colors.add(Color.decode(colorRange.color).getAndroidColor());
        }
        final int[] result = new int[colors.size()];
        for (int i = 0; i < colors.size(); i++) {
            result[i] = colors.get(i);
        }
        return result;
    }
     */
    fun getColors(sid: String?): IntArray {
        val colors = ArrayList<Int?>()
        for (i in colorRanges.indices) {
            val colorRange = colorRanges.get(i)
            if (colorRange.sid == sid) colors.add(decode(colorRange.color!!).androidColor)
        }
        val result = IntArray(colors.size)
        // String debug = "Colors: ";
        for (i in colors.indices) {
            // debug+=", "+colors.get(i).toString();
            result[i] = colors.get(i)!!
        }
        // AppLog.d(debug);
        // AppLog.d("Colors "+result.length);
        return result
    }

    /*
    public float[] getSpacings(String sid, int min, int max, boolean positive)
    {
        ArrayList<Integer> values = new ArrayList<>();
        if((positive && min>0) || (!positive && min<0))
            values.add(min);
        for(int i=1; i<colorRanges.size()-1; i++)
        {
            ColorRange colorRange = colorRanges.get(i);
            if (colorRange.sid.equals(sid) &&
                    (
                            (positive && (colorRange.to>0 || colorRange.from>0))
                                    ||
                                    (!positive && (colorRange.to<0 || colorRange.from<0))
                    )) {
                if(colorRange.from>0 && colorRange.to>0)
                    values.add(colorRange.from);
                else
                    values.add(colorRange.to);
            }
        }
        if((positive && max>0) || (!positive && max<0))
            values.add(max);

        final float[] result = new float[values.size()];
        //String spacings = "Spacings: ";
        for (int i = 0; i < values.size(); i++) {
            result[i] = (float) (values.get(i)-min)/(max-min);
            //spacings+=", "+result[i];
        }
        //AppLog.d(spacings);
        return result;
    }
     */
    fun getSpacings(sid: String?, min: Int, max: Int): FloatArray {
        val values = ArrayList<Float?>()
        // values.add(min+0f);
        for (i in colorRanges.indices) {
            val colorRange = colorRanges.get(i)
            if (colorRange.sid == sid) {
                /*if(colorRange.from>=0 && colorRange.to>=0) {
                    values.add(colorRange.from);
                }
                else
                {
                    values.add(colorRange.to);
                }*/
                values.add((colorRange.to + colorRange.from) / 2f)
            }
        }
        // replace the first one with min
        if (values.size > 0) values.set(0, min + 0f)
        // replace the last one with max
        if (values.size > 0) values.set(values.size - 1, max + 0f)

        // values.add(max+0f);
        val result = FloatArray(values.size)
        // String debug = "Spacings: ";
        for (i in values.indices) {
            result[i] = (values.get(i)!! - min) / (max - min)
            // debug+=", "+values.get(i);
        }
        // AppLog.d(debug);
        // AppLog.d("Spacings "+result.length);
        return result
    }

    val json: String
        get() = (Gson()).toJson(colorRanges.clone())

    fun add(colorRange: ColorRange?) {
        colorRanges.add(colorRange!!)
    }
}
