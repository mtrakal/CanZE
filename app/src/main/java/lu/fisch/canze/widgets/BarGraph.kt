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

import kotlin.math.max
import lu.fisch.awt.Color
import lu.fisch.awt.Graphics
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.actors.Field
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.interfaces.DrawSurfaceInterface

/**
 * Created by robertfisch on 26.10.2015.
 */
class BarGraph : Plotter {
    constructor() : super()

    constructor(x: Int, y: Int, width: Int, height: Int) : super(x, y, width, height)

    constructor(drawSurface: DrawSurfaceInterface?, x: Int, y: Int, width: Int, height: Int) : super(drawSurface, x, y, width, height)

    override fun draw(g: Graphics) {
        // black border
        g.setColor(Color.BLACK)
        g.drawRect(x, y, width, height)

        // calculate fill height
        val fillHeight = ((value - min) / (max - min).toDouble() * (height - 1)).toInt()
        val barWidth = width - max(g.stringWidth(min.toString() + ""), g.stringWidth(max.toString() + "")) - 10 - 10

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

        // draw the graph
        g.drawRect(x + width - barWidth, y, barWidth, height)
        if (values.size > 0) {
            val w = barWidth.toDouble() / values.size
            val h = height.toDouble() / (max - min)

            for (i in values.indices) {
                val mx = i * w
                val my: Double
                val padding = 2
                // max value
                /*
                if(i<maxValues.size()) {
                    my = getHeight() - (maxValues.get(i) - getMin()) * h;
                    g.setColor(Color.GREEN_DARK);
                    g.fillRect(
                            (float) (getX() + getWidth() - barWidth + (int) mx) + padding,
                            (float) (getY() + (int) my),
                            (float) w - 2 * padding,
                            (float) 2 //(getHeight()-my)
                    );
                }
                // min value
                if(i<minValues.size()) {
                    my = getHeight() - (minValues.get(i) - getMin()) * h;
                    g.setColor(Color.GREEN_DARK);
                    g.fillRect(
                            (float) (getX() + getWidth() - barWidth + (int) mx) + padding,
                            (float) (getY() + (int) my),
                            (float) w - 2 * padding,
                            (float) 2 //(getHeight() - my)
                    );
                }
                 */
                // value
                my = height - (values.get(i)!! - min) * h
                g.setColor(Color.RED)
                g.fillRect(
                    (x + width - barWidth + mx.toInt()).toFloat() + padding,
                    (y + my.toInt()).toFloat(),
                    w.toFloat() - 2 * padding,
                    2f, // (getHeight()-my)
                )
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
        if (field.car == 0 || field.car == MainActivity.car) {
            val sid = field.sID

            // AppLog.d("Plotter: "+sid+" --> "+field.getValue());
            val index = sids.indexOf(sid)
            if (index == -1) {
                sids.add(sid)
                values.add(field.getValue())
                // minValues.add(CanzeDataSource.getInstance().getMin(sid));
                // maxValues.add(CanzeDataSource.getInstance().getMax(sid));
            } else {
                setValue(index, field.getValue())
            }
            // only repaint if the last field has been updated
            // if(index==sids.size()-1)
            super.onFieldUpdateEvent(field)
        }
    }
}
