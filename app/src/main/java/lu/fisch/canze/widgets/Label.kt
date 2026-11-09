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

    /* --------------------------------
     * Serialization
     \ ------------------------------ */
    override fun dataToJson(): String = ""

    override fun dataFromJson(json: String?) {
    }
}
