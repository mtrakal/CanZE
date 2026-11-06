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
/*
 * Represents an elemtn which can be draw onto a canvas
 */
package lu.fisch.canze.widgets

import android.graphics.Point
import lu.fisch.awt.Color
import lu.fisch.awt.Graphics
import lu.fisch.awt.Rectangle
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.ColorRanges
import lu.fisch.canze.classes.Intervals
import lu.fisch.canze.classes.Options
import lu.fisch.canze.interfaces.DrawSurfaceInterface
import lu.fisch.canze.interfaces.FieldListener

/**
 * 
 * @author robertfisch
 */
abstract class Drawable : FieldListener {
    /* --------------------------------
      * Getters & setters
      \ ------------------------------ */
    var x: Int = 0
    var y: Int = 0
    var width: Int = 0
    var height: Int = 0
    open var min: Int = 0
    open var max: Int = 0
    var minAlt: Int = 0
    var maxAlt: Int = 0
    var majorTicks: Int = 10
    var minorTicks: Int = 2
    var isShowLabels: Boolean = true
    var isShowValue: Boolean = true
    var isInverted: Boolean = false
    open var value: Int = 0
    var field: Field? = null
        protected set

    @JvmField
    var title: String = ""
    var timeScale: Int = 1

    // colors
    var foreground: Color = Color.BLACK
    var background: Color = Color.WHITE
    var intermediate: Color = Color.GRAY_LIGHT
    var titleColor: Color = Color.BLUE

    var drawSurface: DrawSurfaceInterface? = null

    var sids: ArrayList<String?> = ArrayList<String?>()
        protected set
    var colorRanges: ColorRanges = ColorRanges()

    var intervals: Intervals? = Intervals()
    var options: Options = Options()


    abstract fun draw(g: Graphics)

    fun isInside(p: Point): Boolean {
        val rect = Rectangle(x, y, width, height)
        return rect.contains(p)
    }

    protected fun mkRad(degree: Double): Double {
        return degree / 180.0 * Math.PI
    }

    override fun onFieldUpdateEvent(field: Field) {
        this.field = field
        this.value = field.getValue().toInt()

        drawSurface?.repaint()
    }

    open fun onLayout(landscape: Boolean) {
        // empty
    }

    open fun reset() {
        // empty
    }

    /* --------------------------------
     * Serialization
     \ ------------------------------ */
    abstract fun dataToJson(): String?
    abstract fun dataFromJson(json: String?)

    open fun loadValuesFromDatabase() {
        // empty
    }


    open fun addField(sid: String?) {
        if (!sids.contains(sid)) {
            sids.add(sid)
        }
    }

}
