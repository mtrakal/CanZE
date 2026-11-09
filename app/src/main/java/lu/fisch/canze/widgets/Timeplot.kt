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
import java.util.Calendar
import java.util.Locale
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.classes.TimePoint
import lu.fisch.canze.database.CanzeDataSource
import lu.fisch.canze.interfaces.DrawSurfaceInterface

/**
 * @author robertfisch
 */
class Timeplot : Drawable {
    protected var values: HashMap<String?, ArrayList<TimePoint?>?> = HashMap<String?, ArrayList<TimePoint?>?>()

    var isBackward: Boolean = true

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

    fun addValue(fieldSID: String?, value: Double) {
        var iTime = Calendar.getInstance().timeInMillis
        // with the new dongle, fields may come in too fast, so let's
        // make sure we do not get an overflow >> very slow app reaction
        // maximum each second a new value!
        iTime = (iTime / 1000) * 1000

        // AppLog.d(values.size()+"");
        if (!values.containsKey(fieldSID)) values.put(fieldSID, ArrayList<TimePoint?>())

        // don't add every point, but check if for the given second we already have this point
        // remembering more than one point per second is kind of overkill
        // values.get(fieldSID).add(new TimePoint(Calendar.getInstance().getTimeInMillis(), value));

        // if empty, add

        /* TODO  given crashlitics, I think we should sync this block JM */
        val `val` = values.get(fieldSID)
        if (`val` == null) return
        if (`val`.size == 0) {
            `val`.add(TimePoint(iTime, value))
        } else {
            val lastTP = `val`.get(`val`.size - 1)
            // if this is really a new point, add it
            if (lastTP == null || lastTP.date != iTime) {
                `val`.add(TimePoint(iTime, value))
            } else {
                `val`.set(`val`.size - 1, TimePoint(iTime, value))
            }
        }
    }

    /* --------------------------------
     * Drawing data (the drawing runs on the UI thread, field updates on the poller thread)
     \ ------------------------------ */

    /** A copy of the points of [sid], null when the plot has no list for it. */
    fun pointsOrNull(sid: String?): List<TimePoint?>? = values[sid]?.let { ArrayList(it) }

    /** A copy of the points of [sid]; a field without a list gets an empty one, as the old drawing did. */
    fun points(sid: String?): List<TimePoint?> = ArrayList(values.getOrPut(sid) { ArrayList() } ?: ArrayList())

    /** Whether any field has a list of points (also an empty one). */
    val hasSeries: Boolean
        get() = values.isNotEmpty()

    /** The value text of [sid]: its field with its decimals, else the last point, else "N/A". */
    fun valueText(sid: String?): String {
        val field = Fields.instance.getBySID(sid)
        if (field != null) return String.format(Locale.getDefault(), "%." + field.decimals + "f", field.getValue())
        return values[sid]?.lastOrNull()?.value?.toString() ?: "N/A"
    }

    /** The title per field, separated by "," (a " / " in the title is turned into ", " for good). */
    fun titleParts(): List<String> {
        title = title.replace(" / ", ", ")
        return title.split(",".toRegex()).dropLastWhile { it.isEmpty() }
    }

    override fun onFieldUpdateEvent(field: Field) {
        addValue(field.sID, field.getValue())

        super.onFieldUpdateEvent(field)
    }

    override fun dataToJson(): String {
        val gson = Gson()
        return gson.toJson(values.clone())
    }

    override fun dataFromJson(json: String?) {
        val gson = Gson()
        val fooType = object : TypeToken<HashMap<String?, ArrayList<TimePoint?>?>?>() {
        }.type

        values = gson.fromJson<HashMap<String?, ArrayList<TimePoint?>?>>(json, fooType)
    }

    override fun loadValuesFromDatabase() {
        super.loadValuesFromDatabase()

        // values.clear(); // not needed as items will be replaced anyway!
        for (s in sids.indices) {
            val sid = sids.get(s)
            values.put(sid, (CanzeDataSource.instance?.getData(sid) ?: ArrayList()))
        }
    }

    override fun addField(sid: String?) {
        super.addField(sid)
        if (!values.containsKey(sid)) {
            values.put(sid, ArrayList<TimePoint?>())
        }
    }

    // replaces the values and the list of SIDs (dataFromJson only replaces the values)
    fun replaceValues(values: HashMap<String?, ArrayList<TimePoint?>?>) {
        sids.clear()

        sids.addAll(values.keys)

        this.values = values
    }
}
