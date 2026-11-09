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

import lu.fisch.canze.interfaces.DrawSurfaceInterface

/**
 *
 * @author robertfisch
 */
open class Tacho : Drawable {
    /** Degrees of the dial arc. */
    var angle: Double = 240.0
        protected set

    protected var autoRange: Boolean = false

    var padding: Int = 5
        protected set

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
