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
package lu.fisch.awt

import android.R.attr
import android.graphics.Color
import android.util.TypedValue
import kotlin.Exception
import kotlin.Int
import kotlin.NumberFormatException
import kotlin.String
import kotlin.Throws
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.classes.Crashlytics

class Color {
    var alpha: Int = 0xff
        private set
    var red: Int = 0
        private set
    var green: Int = 0
        private set
    var blue: Int = 0
        private set

    constructor()

    constructor(red: Int, green: Int, blue: Int) {
        this.alpha = 0xff
        this.red = red
        this.green = green
        this.blue = blue
    }

    constructor(alpha: Int, red: Int, green: Int, blue: Int) {
        this.alpha = alpha
        this.red = red
        this.green = green
        this.blue = blue
    }

    val androidColor: Int
        get() = Color.argb(alpha, red, green, blue)

    companion object {
        @JvmField
        val WHITE: lu.fisch.awt.Color = Color(255, 255, 255)

        @JvmField
        val BLACK: lu.fisch.awt.Color = Color(0, 0, 0)

        @JvmField
        val RED: lu.fisch.awt.Color = Color(255, 0, 0)

        @JvmField
        val GREEN: lu.fisch.awt.Color = Color(0, 255, 0)

        @JvmField
        val GREEN_DARK: lu.fisch.awt.Color = Color(0, 128, 0)

        @JvmField
        val BLUE: lu.fisch.awt.Color = Color(0, 0, 255)

        @JvmField
        val GRAY: lu.fisch.awt.Color = Color(138, 138, 138)

        @JvmField
        val GRAY_LIGHT: lu.fisch.awt.Color = Color(204, 204, 204)

        @JvmField
        val GRAY_DARK: lu.fisch.awt.Color = Color(80, 80, 80)

        @JvmField
        val YELLOW: lu.fisch.awt.Color = Color(255, 255, 128)

        @JvmField
        val RENAULT_RED: lu.fisch.awt.Color = Color(250, 36, 4)
        val RENAULT_BLUE: lu.fisch.awt.Color = Color(11, 198, 209)
        val RENAULT_GREEN: lu.fisch.awt.Color = Color(133, 196, 26)
        val RENAULT_YELLOW: lu.fisch.awt.Color = Color(251, 207, 0)

        @JvmStatic
        @Throws(NumberFormatException::class)
        fun decode(nm: String): lu.fisch.awt.Color {
            try {
                val i: Long
                if (nm.startsWith("@")) {
                    // get the id of the color defined in colors.xml. These are static and can be obtained from the Resources
                    val id = MainActivity.getInstance().resources.getIdentifier(nm, "color", MainActivity.getInstance().packageName)
                    // obtain the string assocated with that id and decode it's value
                    i = java.lang.Long.decode(MainActivity.getStringSingle(id))
                } else if (nm.startsWith("?")) {
                    // get the id of the theme based color (see getAttrId method below)
                    val id: Int = getAttrId(nm.substring(nm.lastIndexOf('/') + 1))
                    // get the value associated with that id. This is dynamic and based on the theme.
                    // use the theme of the topmost (latest) activity as it is the only one restarted
                    val value = TypedValue()
                    val theme = MainActivity.getInstance().localTheme
                    if (theme != null) {
                        theme.resolveAttribute(id, value, true)
                        i = value.data.toLong()
                    } else {
                        return Color(0xff, 0x0, 0xff)
                    }
                } else {
                    i = java.lang.Long.decode(nm)
                }
                if (i < 0x1000000) {
                    return Color(
                        ((i shr 16) and 0xFFL).toInt(),
                        ((i shr 8) and 0xFFL).toInt(),
                        (i and 0xFFL).toInt(),
                    )
                }
                return Color(
                    ((i shr 24) and 0xFFL).toInt(),
                    ((i shr 16) and 0xFFL).toInt(),
                    ((i shr 8) and 0xFFL).toInt(),
                    (i and 0xFFL).toInt(),
                )
            } catch (e: NumberFormatException) {
                return Color(0xff, 0x0, 0xff)
            }
        }

        private fun getAttrId(resName: String): Int {
            // obtain the id of an attribute, using reflection.
            try {
                val idField = attr::class.java.getDeclaredField(resName)
                return idField.getInt(idField)
            } catch (e: Exception) {
                Crashlytics.logException(e)
                return -1
            }
        }
    }
}
