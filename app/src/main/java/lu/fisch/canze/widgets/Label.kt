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

import lu.fisch.awt.Graphics
import lu.fisch.canze.interfaces.DrawSurfaceInterface

/**
 * Created by robertfisch on 04.10.2015.
 */
class Label : Drawable {
    private var textSize = -1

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

    override fun onLayout(landscape: Boolean) {
        textSize = -1
    }

    override fun reset() {
        textSize = -1
    }

    override fun draw(g: Graphics) {
        // black border
        //g.setColor(Color.BLACK);
        //g.drawRect(x, y, width, height);

        // background

        g.setColor(background)
        g.fillRect(x, y, width, height)

        // black border
        g.setColor(foreground)
        g.drawRect(x, y, width, height)


        // draw the value
        if (isShowValue) {
            if (field != null) {
                // get text
                val text = (field?.let { f -> String.format("%." + f.decimals.toString() + "f", f.getValue()) } ?: "").trim { it <= ' ' }

                var th: Int
                var tw: Int
                //if(textSize==-1) {
                // init
                textSize = 10
                // find out what the biggest text size could be
                do {
                    g.setTextSize(textSize.toFloat())
                    tw = g.stringWidth(text)
                    th = g.stringHeight(text)
                    textSize++
                } while (th < height * 0.9 && tw < width * 0.9)

                textSize--
                //}
                g.setTextSize(textSize.toFloat())
                tw = g.stringWidth(text)
                th = g.stringHeight(text)

                val tx = x + width / 2 - tw / 2
                val ty = y + height / 2 + th / 2
                //g.setColor(Color.GREEN_DARK);
                g.setColor(foreground)
                g.drawString(text, tx, ty)
            }
        }

        // draw the title
        if (title != null && title != "") {
            g.setColor(titleColor)
            g.setTextSize(20f)
            val tx = x + 8
            val ty = y + g.stringHeight(title) + 8
            g.drawString(title, tx, ty)
        }
    }

    /* --------------------------------
     * Serialization
     \ ------------------------------ */
    override fun dataToJson(): String {
        return ""
    }

    override fun dataFromJson(json: String?) {
    }
}
