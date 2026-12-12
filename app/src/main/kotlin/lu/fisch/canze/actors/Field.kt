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
 * This class represents a field.
 * Other objects can register to be notified.
 */
package lu.fisch.canze.actors

import java.util.Calendar
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.pow
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.classes.trimControlChars
import lu.fisch.canze.domain.settings.FieldOptions
import lu.fisch.canze.interfaces.FieldListener

/**
 * @author robertfisch
 */
open class Field(
    sid: String?,
    frame: Frame,
    from: Short,
    to: Short,
    resolution: Double,
    decimals: Int,
    offset: Long,
    unit: String,
    responseId: String?,
    options: Short,
    name: String?,
    list: String?,
) {
    // the poller thread notifies while screens add and remove listeners on the main thread
    val fieldListeners: CopyOnWriteArrayList<FieldListener?> = CopyOnWriteArrayList()

    val sID: String

    @JvmField
    var frame: Frame
    private var from: Short
    private var to: Short
    private var offset: Long

    @JvmField
    var decimals: Int

    //    public void setId(int id) {
    //        this.id = id;
    //    }
    @JvmField
    var resolution: Double
    private var unit: String

    @JvmField
    var responseId: String?
    private var options: Short // see the options definitions in FieldOptions

    @JvmField
    val name: String?
    private val list: String?

    var rawValue: Double = Double.NaN
        private set
    var stringValue: String? = ""
        private set

    // private int skipsCount = 0;
    var lastRequest: Long
        private set
    private var interval = Int.MAX_VALUE

    var isVirtual: Boolean = false

    /*
        Please note that the offset is applied BEFORE scaling
        The request and response Ids should be stated as HEX strings without leading 0x
        The name is optional and can be used for diagnostice printouts
        The list is optional and can contain a string, semicolon-separated containing a description
          of the value, 0 based
     */
    init {
        if (sid == null || sid == "") {
            if (responseId != null && !responseId.trimControlChars().isEmpty()) {
                this.sID =
                    (Integer.toHexString(frame.fromId) + "." + responseId.trimControlChars() + "." + from).lowercase(Locale.getDefault())
            } else {
                this.sID = (Integer.toHexString(frame.fromId) + "." + from).lowercase(Locale.getDefault())
            }
        } else {
            this.sID = sid.lowercase(Locale.getDefault())
        }
        this.frame = frame
        this.from = from
        this.to = to
        this.offset = offset
        this.resolution = resolution
        this.decimals = decimals
        this.unit = unit
        this.responseId = if (responseId == null) null else responseId.lowercase(Locale.getDefault())
        this.options = options
        this.name = name
        this.list = list

        this.lastRequest = Calendar.getInstance().timeInMillis
    }

    private fun fieldClone(): Field {
        // cloning is only used in this class, method notifyFieldListeners
        val field = Field(this.sID, frame, from, to, resolution, decimals, offset, unit, responseId, options, name, list)
        field.rawValue = this.rawValue
        field.stringValue = this.stringValue
        field.lastRequest = lastRequest
        field.interval = interval
        field.isVirtual = this.isVirtual
        return field
    }

    override fun toString(): String = this.sID + " : " + this.name + " [" + getUnit() + "]"

    val isIsoTp: Boolean
        get() = responseId?.isNotBlank() == true

    val printValue: String
        get() = getValue().toString() + " " + getUnit()

    val listValue: String?
        get() {
            if (list == null) return ("")
            if (list == "") return ("")
            if (java.lang.Double.isNaN(this.rawValue)) return ("")
            val lines: Array<String?> = list.split(";".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
            if (this.rawValue < 0 || this.rawValue >= lines.size) return ("")
            return lines[rawValue.toInt()]
        }

    fun getValue(): Double {
        // double val =  ((value-offset)/(double) divider *multiplier)/(decimals==0?1:decimals);
        var `val` = (this.rawValue - offset) * resolution
        // This is a tricky one. If we are in miles mode, in a virtual field the sources for that
        // field have already been corrected, so this should not be done twice. I.O.W. virtual
        // field values are, by definition already properly corrected.
        if (CanZeApplication.container.appState.milesMode and !this.isVirtual) {
            if (unit.lowercase(Locale.getDefault()).startsWith("km")) {
                `val` = Math.round(`val` / 1.609344 * 10.0) / 10.0
            } else if (unit.lowercase(Locale.getDefault()).endsWith("km")) {
                `val` = Math.round(`val` * 1.609344 * 10.0) / 10.0
            }
            // setUnit(getUnit().replace("km", "mi"));
            return `val`
        }
        return `val`
    }

    val debugValue: String
        get() = getDebugValue("")

    fun getDebugValue(frameError: String): String {
        if (!frameError.isEmpty()) {
            return String.format(Locale.US, "%s,%s,%s,", this.sID, this.name, frameError)
        } else if (this.isString || this.isHexString) {
            return String.format(Locale.US, "%s,%s,%s,", this.sID, this.name, this.stringValue)
        } else if (isList()) {
            return String.format(Locale.US, "%s,%s,%s,", this.sID, this.name, this.listValue)
        } else if (java.lang.Double.isNaN(this.rawValue)) {
            return String.format(Locale.US, "%s,%s,Nan,%s", this.sID, this.name, getUnit())
        }
        return String.format(Locale.US, "%s,%s,%." + this.decimals + "f,%s", this.sID, this.name, getValue(), getUnit())
        // appendResult(field.getSID() + " " + field.getName() + ":" + field.getValue() + field.getUnit() + "\n");
    }

    val max: Double
        get() {
            val `val` = 2.0.pow((to - from + 1).toDouble()).toInt().toDouble()
            return ((`val` - offset) * resolution)
        }

    val min: Double
        get() {
            val `val` = 0.0
            return ((`val` - offset) * resolution)
        }

    /* --------------------------------
     * Listeners management
     \ ------------------------------ */
    fun addListener(fieldListener: FieldListener) {
        if (fieldListeners.addIfAbsent(fieldListener)) {
            // trigger immediate update to pass the reference to this field
            fieldListener.onFieldUpdateEvent(this)
        }
    }

    open fun removeListener(fieldListener: FieldListener?) {
        fieldListeners.remove(fieldListener)
    }

    /**
     * Notify all listeners
     *
     * @param async true for asynchronous notifications (one thread per listener)
     */

    /**
     * Notify all listeners synchronously
     */
    private fun notifyFieldListeners(async: Boolean = false) {
        // this is the only part where cloning is used. Therefor we don't need to worry
        // about cloned frames in the complex frame / field interaction, esp in the Device Class
        if (!async) {
            // iterating a snapshot: a listener removed meanwhile is still notified once
            for (fieldListener in fieldListeners) {
                fieldListener?.onFieldUpdateEvent(this.fieldClone())
            }
        } else {
            // clone the frame to make sure modifications in other threads will not interfere
            // note though that async updating is currently never used
            val clone = this.fieldClone()
            for (fieldListener in fieldListeners) {
                val fieldClone = this.fieldClone()
                if (fieldListener != null) {
                    (
                        Thread(object : Runnable {
                            override fun run() {
                                fieldListener.onFieldUpdateEvent(fieldClone)
                            }
                        })
                        ).start()
                }
            }
        }
    }

    /* --------------------------------
     * Scheduling
    \ ------------------------------ */
    fun updateLastRequest() {
        lastRequest = Calendar.getInstance().timeInMillis
    }

    fun isDue(referenceTime: Long): Boolean = lastRequest + interval < referenceTime

    fun setInterval(interval: Int) {
        this.interval = interval
    }

    fun getInterval(): Int = interval

    /* --------------------------------
     * Getters & setters
    \ ------------------------------ */
    fun getFrom(): Int = from.toInt()

    fun setFrom(from: Short) {
        this.from = from
    }

    fun getTo(): Int = to.toInt()

    fun setTo(to: Short) {
        this.to = to
    }

    fun getOffset(): Double = offset.toDouble()

    fun setOffset(offset: Int) {
        this.offset = offset.toLong()
    }

    fun setValue(value: Double) {
        this.rawValue = value
        if (!java.lang.Double.isNaN(value)) notifyFieldListeners()
    }

    fun setValue(value: String?) {
        this.stringValue = value
        notifyFieldListeners()
    }

    fun setCalculatedValue(value: Double) {
        // inverted conversion.
        var value = value
        if (CanZeApplication.container.appState.milesMode and !this.isVirtual) {
            if (unit.lowercase(Locale.getDefault()).startsWith("km")) {
                value = value * 1.609344
            } else if (unit.lowercase(Locale.getDefault()).endsWith("km")) {
                value = value / 1.609344
            }
        }
        // inverted calculation
        setValue(value / resolution + offset)
    }

    val id: Int
        get() = frame.fromId

    val hexId: String
        get() = frame.fromIdHex

    fun getUnit(): String {
        if (CanZeApplication.container.appState.milesMode) {
            return (unit + "").replace("km", "mi")
        } else {
            return unit
        }
    }

    fun setUnit(unit: String) {
        this.unit = unit
    }

    val requestId: String
        get() {
            val rid = responseId
            if (rid.isNullOrEmpty()) return ("")
            val tmpChars = rid.toCharArray()
            tmpChars[0] -= 0x20.toChar().code
            return String(tmpChars)
        }

    var car: Int
        get() = (options.toInt() and 0x0f)
        set(car) {
            options = ((options.toInt() and 0xfe0) + (car and 0x1f)).toShort()
        }

    fun isCar(car: Int): Boolean = (options.toInt() and car) == car

    val frequency: Int
        get() = frame.interval

    val isSigned: Boolean
        get() = (this.options.toInt() and FieldOptions.FIELD_TYPE_MASK.toInt()) == FieldOptions.FIELD_TYPE_SIGNED.toInt()

    val isString: Boolean
        get() = (this.options.toInt() and FieldOptions.FIELD_TYPE_MASK.toInt()) == FieldOptions.FIELD_TYPE_STRING.toInt()

    val isHexString: Boolean
        get() = (this.options.toInt() and FieldOptions.FIELD_TYPE_MASK.toInt()) == FieldOptions.FIELD_TYPE_HEXSTRING.toInt()

    val isSelfPropelled: Boolean
        get() = ((this.options.toInt() and FieldOptions.FIELD_SELFPROPELLED.toInt()) == FieldOptions.FIELD_SELFPROPELLED.toInt())

    fun isList(): Boolean = list != null && list != ""

    /** How many entries the list of a list field has (0 without a list). */
    val listSize: Int
        get() = list?.split(";")?.count { it.isNotEmpty() } ?: 0
}
