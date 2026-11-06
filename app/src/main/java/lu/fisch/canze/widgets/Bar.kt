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
import kotlin.math.min
import lu.fisch.awt.Color
import lu.fisch.awt.Graphics
import lu.fisch.canze.interfaces.DrawSurfaceInterface

/**
 *
 * @author robertfisch
 */
class Bar : Drawable {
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

    override fun draw(g: Graphics) {
        // black border

        g.setColor(Color.BLACK)
        g.drawRect(x, y, width, height)

        var value = this.value
        if (isInverted) value = -value

        // calculate fill height
        var fillHeight = ((value - min) / (max - min).toDouble() * (height - 1)).toInt()
        if (value < min) {
            fillHeight = ((min - min) / (max - min).toDouble() * (height - 1)).toInt()
        } else if (value > max) {
            fillHeight = ((max - min) / (max - min).toDouble() * (height - 1)).toInt()
        }

        val barWidth = width - max(g.stringWidth(min.toString() + ""), g.stringWidth(max.toString() + "")) - 10 - 10 - g.stringHeight(title) - 4
        var startY = y + height - fillHeight

        // if min is below zero, we want to start at that position
        if (min < 0) {
            val zero = ((0 - min) / (max - min).toDouble() * (height - 1)).toInt()
            startY = y + zero

            if (value > 0) {
                fillHeight = zero - (height - fillHeight)
                startY -= fillHeight
            } else {
                fillHeight = zero - fillHeight
            }
        }

        // draw the filled part
        g.drawRect(x + width - barWidth, y, barWidth, height)
        g.setColor(Color.RED)

        val sid = sids.get(0)
        if (options.getOption(sid) != null &&
            options.getOption(sid)!!.contains("gradient")
        ) {
            val colors = colorRanges.getColors(sid)
            val spacings = colorRanges.getSpacings(sid, min, max)
            if (colors.size == spacings.size) {
                g.setGradient(0, height - 1, 0, 0, colors, spacings)
            }
        }

        g.fillRect(x + 1 + width - barWidth, startY, barWidth - 2, fillHeight)

        g.clearGradient()

        // draw the ticks
        if (minorTicks > 0 || majorTicks > 0) {
            g.setColor(Color.GRAY_DARK)
            var toTicks = minorTicks
            if (toTicks == 0) toTicks = majorTicks
            val accel = height.toDouble() / ((max - min) / toTicks.toDouble())
            var ax: Double
            var ay: Double
            var bx = 0.0
            var by = 0.0
            var actual = min
            var sum = 0
            var i = height.toDouble()
            while (i >= 0) {
                if (minorTicks > 0) {
                    ax = (x + width - barWidth - 5).toDouble()
                    ay = y + i
                    bx = (x + width - barWidth).toDouble()
                    by = y + i
                    g.drawLine(ax.toInt(), ay.toInt(), bx.toInt(), by.toInt())
                }
                // draw majorTicks
                if (majorTicks != 0 && sum % majorTicks == 0) {
                    if (majorTicks > 0) {
                        ax = (x + width - barWidth - 10).toDouble()
                        ay = y + i
                        bx = (x + width - barWidth).toDouble()
                        by = y + i
                        g.drawLine(ax.toInt(), ay.toInt(), bx.toInt(), by.toInt())

                        if (ay != (y + height).toDouble() && i.toInt() != 0) {
                            g.setColor(Color.WHITE)
                            g.drawLine(x + 1 + width - barWidth, ay.toInt(), x + width - 1, by.toInt())
                            g.setColor(Color.GRAY_DARK)
                        }
                    }

                    // draw String
                    if (isShowLabels) {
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
        // draw the value
        if (isShowValue) {
            g.setTextSize(min(width / 7, 40).toFloat())
            val text = (field?.let { f -> String.format("%." + f.decimals.toString() + "f", f.getValue()) } ?: "")
            val tw = g.stringWidth(text)
            val th = g.stringHeight(text)
            val tx = x + width - barWidth / 2 - tw / 2
            val ty = y + height / 2 + th / 2
            g.setColor(Color.BLACK)
            g.drawString(text, tx, ty)
        }
        // draw the title
        if (title != null && title != "") {
            g.setColor(titleColor)
            g.setTextSize(16f)
            val tw = g.stringWidth(title)
            val th = g.stringHeight(title)
            val tx = x // x+width-barWidth/2-tw/2;
            val ty = y + height // getY()+getHeight()-8;
            g.rotate(-90f, tx.toFloat(), ty.toFloat())
            g.drawString(title, tx + 4, ty + th + 2)
            g.rotate(90f, tx.toFloat(), ty.toFloat())
        }
    }

    /* --------------------------------
     * Serialization
     \ ------------------------------ */
    override fun dataToJson(): String = ""

    override fun dataFromJson(json: String?) {
    }
}
