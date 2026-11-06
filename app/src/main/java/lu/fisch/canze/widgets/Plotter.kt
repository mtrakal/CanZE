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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import lu.fisch.awt.Color
import lu.fisch.awt.Graphics
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.Crashlytics
import lu.fisch.canze.database.CanzeDataSource
import lu.fisch.canze.domain.logging.AppLog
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

    override fun draw(g: Graphics) {
        // black border
        // g.setColor(Color.BLACK);
        // g.drawRect(x, y, width, height);

        // background

        g.setColor(background)
        g.fillRect(x, y, width, height)

        // black border
        g.setColor(foreground)
        g.drawRect(x, y, width, height)

        // calculate fill height
        val fillHeight = ((value - min) / (max - min).toDouble() * (height - 1)).toInt()
        var barWidth = width - max(g.stringWidth(min.toString() + ""), g.stringWidth(max.toString() + "")) - 10 - 10
        var spaceAlt = max(g.stringWidth(minAlt.toString() + ""), g.stringWidth(maxAlt.toString() + "")) + 10 + 10
        // reduce with if second y-axe is used
        if (minAlt == -1 && maxAlt == -1) {
            spaceAlt = 0
        }
        barWidth -= spaceAlt

        // what is the graph height
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val graphHeight = height - g.stringHeight(sdf.format(Calendar.getInstance().getTime())) - 5

        // draw the ticks
        if (minorTicks > 0 || majorTicks > 0) {
            var toTicks = minorTicks
            if (toTicks == 0) toTicks = majorTicks
            val accel = height.toDouble() / ((max - min) / toTicks.toDouble())
            var ax: Double
            var ay: Double
            var bx: Double
            var by: Double
            var actual = min
            var sum = 0
            var i = height.toDouble()
            while (i >= 0) {
                if (minorTicks > 0) {
                    g.setColor(Color.GRAY)
                    ax = (x + width - barWidth - 5).toDouble()
                    ay = y + i
                    bx = (x + width - barWidth).toDouble()
                    by = y + i
                    g.drawLine(ax.toInt(), ay.toInt(), bx.toInt(), by.toInt())
                }
                // draw majorTicks
                if (majorTicks != 0 && sum % majorTicks == 0) {
                    if (majorTicks > 0) {
                        g.setColor(Color.GRAY_LIGHT)
                        ax = (x + width - barWidth - 10).toDouble()
                        ay = y + i
                        bx = (x + width).toDouble()
                        by = y + i
                        g.drawLine(ax.toInt(), ay.toInt(), bx.toInt(), by.toInt())

                        g.setColor(Color.GRAY)
                        ax = (x + width - barWidth - 10).toDouble()
                        ay = y + i
                        bx = (x + width - barWidth).toDouble()
                        by = y + i
                        g.drawLine(ax.toInt(), ay.toInt(), bx.toInt(), by.toInt())
                    }

                    // draw String
                    if (isShowLabels) {
                        g.setColor(Color.GRAY)
                        val text = (actual).toString() + ""
                        val sw = g.stringWidth(text).toDouble()
                        bx = x + width - barWidth - 16 - sw
                        by = y + i
                        g.drawString(text, (bx).toInt(), (by + g.stringHeight(text) * (1 - i / height)).toInt())
                    }

                    actual += majorTicks
                }
                sum += minorTicks
                i -= accel
            }
        }

        // draw the horizontal grid
        /*
        g.setColor(getIntermediate());
        long start = Calendar.getInstance().getTimeInMillis()/1000;
        int interval = 60/timeScale;
        for(long x=width-(start%interval)-spaceAlt; x>=width-barWidth-spaceAlt; x-=interval)
        {
            g.drawLine(x, 1, x, graphHeight + 5);
        }
         */

        /*
        AppLog.d("Values "+values.size());
        AppLog.d("Values min "+minValues.size());
        AppLog.d("Values max "+maxValues.size());/ **/

        // draw the graph
        g.drawRect(x + width - barWidth, y, barWidth, height)
        // min & max
        /*
        if(minValues.size()>0)
        {
            double w = (double) barWidth/minValues.size();
            double h = (double) getHeight()/(getMax()-getMin()+1);

            double lastX = Double.NaN;
            double lastY = Double.NaN;
            g.setColor(Color.GREEN_DARK);
            for(int i=0; i<minValues.size(); i++)
            {
                double mx = w/2+i*w;
                double my = getHeight()-(minValues.get(i)-getMin())*h;
                if(minValues.get(i)==getMin())
                    my = getHeight()-(values.get(i)-getMin())*h;
                int rayon = 2;
                g.fillOval(getX()+getWidth()-barWidth+(int)mx-rayon,getY()+(int)my-rayon,2*rayon+1,2*rayon+1);
                if(i>0)
                {
                    g.drawLine(getX()+getWidth()-barWidth+(int)lastX,
                            getY()+(int)lastY,
                            getX()+getWidth()-barWidth+(int)mx,
                            getY()+(int)my);
                }
                lastX=mx;
                lastY=my;
            }
        }
        if(maxValues.size()>0)
        {
            double w = (double) barWidth/maxValues.size();
            double h = (double) getHeight()/(getMax()-getMin()+1);

            double lastX = Double.NaN;
            double lastY = Double.NaN;
            g.setColor(Color.BLUE);
            for(int i=0; i<maxValues.size(); i++)
            {
                double mx = w/2+i*w;
                double my = getHeight()-(maxValues.get(i)-getMin())*h;
                int rayon = 2;
                g.fillOval(getX()+getWidth()-barWidth+(int)mx-rayon,getY()+(int)my-rayon,2*rayon+1,2*rayon+1);
                if(i>0)
                {
                    g.drawLine(getX()+getWidth()-barWidth+(int)lastX,
                            getY()+(int)lastY,
                            getX()+getWidth()-barWidth+(int)mx,
                            getY()+(int)my);
                }
                lastX=mx;
                lastY=my;
            }
        }
         */
        // values
        // AppLog.d("PLOTTER SIZE: "+values.size());
        if (values.size > 0) {
            val w = barWidth.toDouble() / values.size
            val h = height.toDouble() / (max - min)

            var lastX = Double.NaN
            var lastY = Double.NaN
            var min = Double.NaN
            var max = Double.NaN

            if (values.size > 0) min = values.get(0)!!
            max = min

            g.setColor(Color.RED)
            for (i in values.indices) {
                // calculate min / max
                if (values.get(i)!! < min) min = values.get(i)!!
                if (values.get(i)!! > max) max = values.get(i)!!

                try {
                    // AppLog.d("Value "+i+": "+values.get(i));
                    // AppLog.d("Value "+i+": "+values.get(i)+" Max: "+getMax()+" Min: "+getMin()+" height: "+getHeight()+" h: "+h);
                    val mx = w / 2 + i * w
                    val my = height - (values.get(i)!! - min) * h
                    val rayon = 2
                    g.fillOval(x + width - barWidth + mx.toInt() - rayon, y + my.toInt() - rayon, 2 * rayon + 1, 2 * rayon + 1)
                    if (i > 0) {
                        g.drawLine(
                            x + width - barWidth + lastX.toInt(),
                            y + lastY.toInt(),
                            x + width - barWidth + mx.toInt(),
                            y + my.toInt(),
                        )
                    }
                    lastX = mx
                    lastY = my
                } catch (e: IndexOutOfBoundsException) {
                    /* simply ignore */
                } catch (e: NullPointerException) {
                }
            }

            // draw min & max
            if (isShowValue) {
                g.setColor(titleColor)
                g.setTextSize(20f)

                val tx = x + width - 8 - spaceAlt
                var ty = y
                val dy = g.stringHeight("Ip") + 4 // full height and undersling

                var text = "min: " + String.format("%.2f", min)
                var tw = g.stringWidth(text)
                ty += dy
                g.drawString(text, tx - tw, ty)

                text = "max: " + String.format("%.2f", max)
                tw = g.stringWidth(text)
                ty += dy
                g.drawString(text, tx - tw, ty)
            }
        }

        // draw the title
        if (title != null && title != "") {
            g.setColor(titleColor)
            g.setTextSize(20f)
            val th = g.stringHeight(title)
            val tx = x + width - barWidth + 8
            val ty = y + th + 4
            g.drawString(title, tx, ty)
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
