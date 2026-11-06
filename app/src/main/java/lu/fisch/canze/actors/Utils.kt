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
 * Some convertion utilities.
 */
package lu.fisch.canze.actors

import java.util.Locale
import lu.fisch.canze.activities.MainActivity


/**
 * 
 * @author robertfisch
 */
class Utils {
    fun printHexBinary(data: ByteArray): String {
        val r = StringBuilder(data.size * 2)
        for (b in data) {
            r.append(hexCode[(b.toInt() shr 4) and 0xF])
            r.append(hexCode[(b.toInt() and 0xF)])
        }
        return r.toString()
    }

    companion object {
        /**
         * Converts a string in hexadecimals format into a byte array
         * @param hexString     the hexadecimal string
         * @return
         */
        @JvmStatic
        @Throws(IllegalArgumentException::class)
        fun toIntArray(hexString: String): IntArray {
            // make shure the string has an even length
            // cut the last symbol if length is odd
            //if(hexString.length()%2==1) hexString=hexString.substring(0, hexString.length()-1);
            return parseHexBinary(hexString)
        }

        @JvmStatic
        fun toIntArray(byteArray: ByteArray): IntArray {
            val toIntArray = IntArray(byteArray.size)
            for (i in byteArray.indices) toIntArray[i] = (if (byteArray[i] < 0) 256 + byteArray[i] else byteArray[i].toInt())
            return toIntArray
        }

        @JvmStatic
        fun get8Bit(b: Int): String {
            return String.format("%8s", Integer.toBinaryString(b and 0xFF)).replace(' ', '0')
        }

        @JvmStatic
        fun getFirstNibble(b: Int): Int {
            return (b shr 4)
        }

        @JvmStatic
        fun getLastNibble(b: Int): Int {
            return (b and 0x0F)
        }

        @JvmStatic
        fun main(args: Array<String>) {
            val valueO = 0x1A as Int
            var value = valueO
            println("Value = " + (value) + " / " + get8Bit(value))

            value = valueO
            value = getFirstNibble(value)
            println("First = " + (value) + " / " + get8Bit(value))

            value = valueO
            value = getLastNibble(value)
            println("Last  = " + (value) + " / " + get8Bit(value))
        }


        // source: http://stackoverflow.com/questions/140131/convert-a-string-representation-of-a-hex-dump-to-a-byte-array-using-java
        @JvmStatic
        @Throws(IllegalArgumentException::class)
        fun parseHexBinary(s: String): IntArray {
            val len = s.length

            // "111" is not a valid hex encoding.
            require(len % 2 == 0) { "hexBinary needs to be even-length: " + s }

            val out = IntArray(len / 2)

            var i = 0
            while (i < len) {
                val h: Int = hexToBin(s.get(i))
                val l: Int = hexToBin(s.get(i + 1))
                require(!(h == -1 || l == -1)) { "contains illegal character for hexBinary: " + s }

                out[i / 2] = (h * 16 + l)
                i += 2
            }

            return out
        }

        private fun hexToBin(ch: Char): Int {
            if ('0' <= ch && ch <= '9') return ch.code - '0'.code
            if ('A' <= ch && ch <= 'F') return ch.code - 'A'.code + 10
            if ('a' <= ch && ch <= 'f') return ch.code - 'a'.code + 10
            return -1
        }

        private val hexCode = "0123456789ABCDEF".toCharArray()

        @JvmStatic
        fun kmOrMiles(km: Double): Double {
            if (MainActivity.milesMode) return km / 1.609344
            return km
        }

        /**
         * Get a resource from its name
         * @param resName Resource name
         * @param c Resource class
         * @return int
         * @see "https://stackoverflow.com/a/4428288/4011313"
         */
        @JvmStatic
        @Throws(NoSuchFieldException::class, SecurityException::class, IllegalAccessException::class)
        fun getResId(resName: String, c: Class<*>): Int {
            val idField = c.getDeclaredField(resName)
            return idField.getInt(idField)
        }

        /**
         * Capitalize the first letter of a String
         * @param str
         * @return String
         * @see "https://stackoverflow.com/a/62404137/4011313"
         */
        @JvmStatic
        fun capitalizeString(str: String): String? {
            var retStr: String? = str
            try {
                // We can face index out of bound exception if the string is null
                retStr = str.substring(0, 1).uppercase(Locale.getDefault()) + str.substring(1).lowercase(Locale.getDefault())
            } catch (e: Exception) {
            }
            return retStr
        }
    }
}
