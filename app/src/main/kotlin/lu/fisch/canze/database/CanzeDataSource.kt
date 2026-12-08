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
package lu.fisch.canze.database

import android.content.ContentValues
import android.content.Context
import android.database.SQLException
import android.database.sqlite.SQLiteDatabase
import java.util.Calendar
import kotlin.Exception
import kotlin.Long
import kotlin.String
import kotlin.Throws
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.actors.Field
import lu.fisch.canze.classes.TimePoint
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.interfaces.FieldListener

class CanzeDataSource private constructor(context: Context?) : FieldListener {
    // Database fields
    private var database: SQLiteDatabase? = null
    private val dbHelper: CanzeOpenHelper

    @Throws(SQLException::class)
    fun open() {
        database = dbHelper.writableDatabase
    }

    fun close() {
        dbHelper.close()
    }

    fun reinit() {
        dbHelper.reinit(database)
    }

    private val lasts = HashMap<String?, TimePoint?>()

    init {
        dbHelper = CanzeOpenHelper(context)
    }

    fun insert(field: Field) {
        // the made-up values of the demo mode stay out of the history
        if (CanZeApplication.container.appState.demoMode) return
        if (!java.lang.Double.isNaN(field.getValue())) {
            // AppLog.d("CanzeDataSource: inserting "+field.getValue()+" for "+field.getSID());
            val values = ContentValues()
            values.put("sid", field.sID)
            // values.put("moment", Calendar.getInstance().getTimeInMillis());
            var iTime = Calendar.getInstance().timeInMillis
            // with the new dongle, fields may come in too fast, so let's
            // make sure we do not get an overflow >> very slow app reaction
            // maximum each second a new value!
            iTime = (iTime / 1000) * 1000
            values.put("moment", iTime)
            values.put("value", field.getValue())

            // if this is really a new point, insert it
            // if(getLastTime(field.getSID())!=iTime)
            val lastTP = lasts.get(field.sID)
            try {
                if (lastTP == null || lastTP.date != iTime) {
                    database!!.insert("data", null, values)
                } else if (lastTP.value < field.getValue()) {
                    // delete the value from the DB
                    delete(field.sID, iTime)
                    // insert a new value into the DB
                    database?.insert("data", null, values)
                }
            } catch (e: Exception) {
                // do nothing
            }
            lasts.put(field.sID, TimePoint(iTime, field.getValue()))
        }
    }

    fun cleanUp() {
        try {
            val limit: Long = Calendar.getInstance().timeInMillis - LIMIT
            val c = database!!.rawQuery("DELETE FROM data WHERE moment<" + limit, null)
            c.close()
        } catch (e: Exception) {
            // do nothing
        }
    }

    fun clear() {
        try {
            dbHelper.reinit(database)
            // database.rawQuery("DELETE FROM data",null);
        } catch (e: Exception) {
            // do nothing
        }
    }

    fun delete(sid: String?, moment: Long) {
        try {
            val c = database!!.rawQuery("DELETE FROM data WHERE sid='" + sid + "' AND moment='" + moment + "'", null)
            c.close()
        } catch (e: Exception) {
            // do nothing
        }
    }

    fun getLast(sid: String?): Double {
        var data = Double.NaN

        try {
            val c = database!!.rawQuery("SELECT * FROM data WHERE sid='" + sid + "' ORDER BY moment DESC LIMIT 1", null)
            // AppLog.d("CanzeDataSource: getting last for "+sid);
            c.moveToFirst()
            if (!c.isAfterLast) {
                data = c.getDouble(c.getColumnIndexOrThrow("value"))
                // AppLog.d("CanzeDataSource: got value "+data);
            }
            // make sure to close the cursor
            c.close()
        } catch (e: Exception) {
            // do nothing
        }

        return data
    }

    fun getLastTime(sid: String?): Long {
        var data: Long = -1

        try {
            val c = database!!.rawQuery("SELECT * FROM data WHERE sid='" + sid + "' ORDER BY moment DESC LIMIT 1", null)
            // AppLog.d("CanzeDataSource: getting last for "+sid);
            c.moveToFirst()
            if (!c.isAfterLast) {
                data = c.getLong(c.getColumnIndexOrThrow("moment"))
                // AppLog.d("CanzeDataSource: got value "+data);
            }
            // make sure to close the cursor
            c.close()
        } catch (e: Exception) {
            // do nothing
        }

        return data
    }

    fun getMax(sid: String?): Double {
        var data = Double.NaN

        try {
            val c = database!!.rawQuery("SELECT MAX(value) FROM data WHERE sid='" + sid + "' ORDER BY moment DESC LIMIT 1", null)
            // AppLog.d("CanzeDataSource: getting last for "+sid);
            c.moveToFirst()
            if (!c.isAfterLast) {
                data = c.getDouble(0)
                // AppLog.d("CanzeDataSource: got value "+data);
            }
            // make sure to close the cursor
            c.close()
        } catch (e: Exception) {
            // do nothing
        }

        return data
    }

    fun getMin(sid: String?): Double {
        var data = Double.NaN

        try {
            val c = database!!.rawQuery("SELECT MIN(value) FROM data WHERE sid='" + sid + "' ORDER BY moment DESC LIMIT 1", null)
            // AppLog.d("CanzeDataSource: getting last for "+sid);
            c.moveToFirst()
            if (!c.isAfterLast) {
                data = c.getDouble(0)
                // AppLog.d("CanzeDataSource: got value "+data);
            }
            // make sure to close the cursor
            c.close()
        } catch (e: Exception) {
            // do nothing
        }

        return data
    }

    fun getData(sid: String?): ArrayList<TimePoint?> {
        val data = ArrayList<TimePoint?>()

        try {
            val c = database!!.rawQuery("SELECT * FROM data WHERE sid='" + sid + "' ORDER BY moment ASC", null)
            c.moveToFirst()
            while (!c.isAfterLast) {
                val b = TimePoint(
                    c.getLong(c.getColumnIndexOrThrow("moment")),
                    c.getDouble(c.getColumnIndexOrThrow("value")),
                )
                data.add(b)
                c.moveToNext()
            }
            // make sure to close the cursor
            c.close()
        } catch (e: Exception) {
            // do nothing
        }

        return data
    }

    /*
     * FieldListener implementation
     */
    override fun onFieldUpdateEvent(field: Field) {
        insert(field)
    }

    companion object {
        private val LIMIT = (60 * 60 * 1000).toLong() // 1 h

        // let it crash on the caller to see where it comes from
        // if (instance == null) throw new Error("Must call at least once with given context!");
        /*
         * Singleton stuff
         */
        @JvmStatic
        var instance: CanzeDataSource? = null
            private set

        @JvmStatic
        fun getInstance(context: Context?): CanzeDataSource = instance ?: CanzeDataSource(context).also { instance = it }
    }
}
