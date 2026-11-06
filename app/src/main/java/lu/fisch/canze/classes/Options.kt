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

/**
 * Created by robertfisch on 07.11.2015.
 */
class Options {
    private var intervals = HashMap<String?, String?>()

    constructor()

    constructor(json: String?) {
        val gson = Gson()
        val tt = object : TypeToken<HashMap<String?, String?>?>() {}.type
        intervals = gson.fromJson<HashMap<String?, String?>>(json, tt)
    }

    fun getOption(sid: String?): String? {
        if (intervals.containsKey(sid)) {
            return intervals.get(sid)
        } else {
            return null
        }
    }

    val json: String
        get() = (Gson()).toJson(intervals.clone())

    fun add(sid: String?, option: String?) {
        intervals.put(sid, option)
    }
}
