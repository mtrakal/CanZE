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

import android.content.res.Resources
import android.graphics.Point
import android.util.TypedValue
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import lu.fisch.awt.Color
import lu.fisch.awt.Graphics
import lu.fisch.awt.Polygon
import lu.fisch.canze.interfaces.DrawSurfaceInterface

/**
 *
 * @author robertfisch
 */
open class Tacho : Drawable {
    protected var angle: Double = 240.0

    protected var autoRange: Boolean = false

    protected var padding: Int = 5

    constructor() : super()

    constructor(drawSurface: DrawSurfaceInterface?, x: Int, y: Int, width: Int, height: Int) {
        this.drawSurface = drawSurface
        this.x = x
        this.y = y
        this.width = width
        this.height = height
    }

    constructor(x: Int, y: Int, width: Int, height: Int) {
        this.x = x
        this.y = y
        this.width = width
        this.height = height
    }

    override fun draw(g: Graphics) {
        // clean the surface
        // g.setColor(Color.WHITE);
        // g.fillRect(0,0,getWidth(),getHeight());
        // background
        g.setColor(background)
        g.fillRect(x, y, width, height)

        // black border
        g.setColor(foreground)
        g.drawRect(x, y, width, height)

        g.setTextSize(12f)

        val alpha = (360 - angle) / 2.0

        // determine the rayon to be used
        var rayon = 0.0
        if (angle >= 180) {
            rayon = min(width / 2.0, height / (1 + sin(mkRad(90 - alpha)))) - padding
        } else {
            rayon = min((width / 2) / cos(mkRad(90 - angle / 2)), height.toDouble()) - padding
        }
        // determine center point
        val center = Point(x + (width / 2), y + (rayon + padding).toInt())

        // g.setColor(Color.BLACK);
        g.setColor(foreground)
        g.drawRect(x, y, width, height)
        // draw the frame
        // g.setColor(Color.GRAY_DARK);
        g.setColor(intermediate)
        var ax: Double
        var ay: Double
        var bx = 0.0
        var by = 0.0
        // draw right arm
        ax = center.x + rayon * cos(mkRad(-90 + alpha))
        ay = center.y - rayon * sin(mkRad(-90 + alpha))
        // g.drawLine(center.x,center.y,(int)ax,(int)ay);
        // draw arc
        var i = -90 + alpha
        while (i <= 360 - 90 - alpha) {
            bx = center.x + rayon * cos(mkRad(i))
            by = center.y - rayon * sin(mkRad(i))
            g.drawLine(ax.toInt(), ay.toInt(), bx.toInt(), by.toInt())
            ax = bx
            ay = by
            i += 2.0
        }
        // draw left arm
        ax = center.x + rayon * cos(mkRad(-90 - alpha))
        ay = center.y - rayon * sin(mkRad(-90 - alpha))
        // g.drawLine(center.x,center.y,(int)ax,(int)ay);
        // draw last chunk of arc
        g.drawLine(ax.toInt(), ay.toInt(), bx.toInt(), by.toInt())
        // draw the labels
        g.setColor(foreground)
        // g.setColor(Color.BLACK);
        val dist = 360 - 2 * alpha
        var actual = min
        // draw the minor ticks
        if (minorTicks > 0 || majorTicks > 0) {
            // g.setColor(Color.GRAY_DARK);
            g.setColor(intermediate)
            var toTicks = minorTicks
            if (toTicks == 0) toTicks = majorTicks
            val accel = dist / ((max - min) / toTicks)
            var sum = 0
            var i = 360 - 90 - alpha
            while (i > (-90 + alpha).toInt() - accel) {
                if (minorTicks > 0) {
                    ax = center.x + (rayon) * cos(mkRad(i))
                    ay = center.y - (rayon) * sin(mkRad(i))
                    bx = center.x + (rayon - 6) * cos(mkRad(i))
                    by = center.y - (rayon - 6) * sin(mkRad(i))
                    g.drawLine(ax.toInt(), ay.toInt(), bx.toInt(), by.toInt())
                }
                // draw majorTicks
                if (majorTicks != 0 && sum % majorTicks == 0) {
                    if (majorTicks > 0) {
                        ax = center.x + (rayon) * cos(mkRad(i))
                        ay = center.y - (rayon) * sin(mkRad(i))
                        bx = center.x + (rayon - 12) * cos(mkRad(i))
                        by = center.y - (rayon - 12) * sin(mkRad(i))
                        g.drawLine(ax.toInt(), ay.toInt(), bx.toInt(), by.toInt())
                    }

                    // draw String
                    if (isShowLabels) {
                        bx = center.x + (rayon - 24) * cos(mkRad(i))
                        by = center.y - (rayon - 24) * sin(mkRad(i))
                        val text = (actual).toString() + ""
                        val sw = g.stringWidth(text).toDouble()
                        g.drawString(text, (bx - (sw / 2.0 + sw / 2.0 * cos(mkRad(i)))).toInt(), (by + g.stringHeight(text) / 2).toInt())
                    }

                    actual += majorTicks
                }
                sum += minorTicks
                i -= accel
            }
        }
        // draw the needle
        g.setColor(Color.RED)
        val rota = 90 + alpha + dist * (value - min) / (max - min)
        val p = Polygon()
        val needleLength = rayon - 45
        val pointerLength = rayon * 0.1
        val angleDiff = 5.0
        p.addPoint(
            center.x,
            center.y,
        )
        p.addPoint(
            (center.x + (needleLength - pointerLength) * cos(mkRad(rota + angleDiff))).toInt(),
            (center.y + (needleLength - pointerLength) * sin(mkRad(rota + angleDiff))).toInt(),
        )
        p.addPoint(
            (center.x + needleLength * cos(mkRad(rota))).toInt(),
            (center.y + needleLength * sin(mkRad(rota))).toInt(),
        )
        p.addPoint(
            (center.x + (needleLength - pointerLength) * cos(mkRad(rota - angleDiff))).toInt(),
            (center.y + (needleLength - pointerLength) * sin(mkRad(rota - angleDiff))).toInt(),
        )
        g.fillPolygon(p)
        // draw the value
        if (isShowValue) {
            if (field != null) {
                // g.setTextSize(Math.min(width / 7, 40));
                g.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 22f, Resources.getSystem().displayMetrics))
                val text = (field?.let { f -> String.format("%." + f.decimals.toString() + "f", f.getValue()) } ?: "")
                val tw = g.stringWidth(text)
                val th = g.stringHeight(text)
                val tx = center.x - tw / 2 - 3
                val ty = center.y + th
                g.setColor(background)
                // g.setColor(Color.WHITE);
                g.fillRect(tx - 1, ty - th, tw + 7, th + 5)
                // g.setColor(Color.BLACK);
                // g.drawRect(tx - 1, ty - th, tw + 7, th +5);
                g.setColor(foreground)
                // g.setColor(Color.GREEN_DARK);
                g.drawString(text, tx, ty)
            }
        }
        // draw the title
        if (title != null && title != "") {
            // g.setColor(Color.BLUE);
            g.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 14f, Resources.getSystem().displayMetrics))
            // g.setTextSize(20);
            val tw = g.stringWidth(title)
            // int th = g.stringHeight(title);
            val tx = x + width / 2 - tw / 2
            val ty = y + height - 8
            g.drawString(title, tx, ty)
        }
    }

    /* --------------------------------
     * Getters & setters
     \ ------------------------------ */

    override var value: Int
        get() = super.value
        set(newValue) {
            var clamped = newValue
            if (autoRange) {
                if (clamped < min) {
                    min = clamped
                } else if (clamped > max) {
                    max = clamped
                }
            } else {
                if (clamped < min) {
                    clamped = min
                } else if (clamped > max) {
                    clamped = max
                }
            }
            super.value = clamped
        }

    /* --------------------------------
     * Serialization
     \ ------------------------------ */
    override fun dataToJson(): String? = ""

    override fun dataFromJson(json: String?) {
    }
}
