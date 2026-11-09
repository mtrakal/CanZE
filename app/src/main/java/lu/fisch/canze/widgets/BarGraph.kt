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

import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.actors.Field
import lu.fisch.canze.interfaces.DrawSurfaceInterface

/**
 * Created by robertfisch on 26.10.2015.
 */
class BarGraph : Plotter {
    constructor() : super()

    constructor(x: Int, y: Int, width: Int, height: Int) : super(x, y, width, height)

    constructor(drawSurface: DrawSurfaceInterface?, x: Int, y: Int, width: Int, height: Int) : super(drawSurface, x, y, width, height)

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
