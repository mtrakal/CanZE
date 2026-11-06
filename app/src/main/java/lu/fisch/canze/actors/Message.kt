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
 * This class represents a CAN frame
 */
package lu.fisch.canze.actors

import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.classes.FieldLogger


/**
 * 
 * @author robertfisch
 */
class Message(frame: Frame, data: String, error: Boolean) {
    /* public void setData(String data) {
            this.data = data;
        }*/
    // A message represents a message coming from a device as a result from a frame request.
    // Note that for ISO-TP frames, a frame is always a sub-frame. It's parent frame is one
    // related to the ECU
    // If a communication error occurs while fetching a message, the error flag is set to true and
    // the data part now represents a readable error.
    //
    // If the ECU reports an error (as opposed to a comms error), error7f is raised. This is done
    // since in this case a reinitialization of the dongle makes no sense.
    // While the Message object does not automatically trigger field updates related the frame,
    // it provides methods to do so, both for an error or all good condition.
    val frame: Frame
    private val data: String?

    /* public void setFrame(Frame frame) {
         this.frame = frame;
     } */
    val isError: Boolean
    val isError7f: Boolean

    init {
        MainActivity.debug("Message.new.data:" + data)
        this.frame = frame
        if (frame.isIsoTp && data.startsWith("7f")) {
            this.isError7f = true
            this.isError = true
            this.data = "-E-Message.isotp.startswith7f"
        } else {
            this.data = data
            this.isError = error
            this.isError7f = false
        }
    }

    /* --------------------------------
     * Getters & setters
     \ ------------------------------ */
    fun getData(): String {
        return if (this.isError || data == null) "" else data
    }

    fun getError(): String? {
        return if (this.isError) data else ""
    }

    fun onMessageIncompleteEvent() {
        // simply update the fields last request datetime to send them to the back end of the queue
        for (field in frame.allFields) {
            field?.updateLastRequest()
            //field.setValue(Double.NaN);
        }
    }

    fun onMessageCompleteEvent() {
        // If a message frame comes in, simply update all fields that are defined for it.
        // Note that for an IsoTP field, the getFrame() method returns as sub-frame. The sub-frame's
        // getAllFields() method only returns the fields with the same responseId.

        // This method is called from DtcActivity ("manual mode") and
        // Device.queryNextFilter ("auto mode")

        if (this.isError) return

        val binString = this.asBinaryString
        for (field in frame.allFields) {
            if (field != null) onMessageCompleteEventField(binString, field)
        }
    }

    private fun onMessageCompleteEventField(binString: String, field: Field) {
        var binString = binString
        if (binString.length >= field.getTo() && field.responseId != "999999") {
            // parseInt --> signed, so the first bit is "cut-off"!
            try {
                binString = binString.substring(field.getFrom(), field.getTo() + 1)
                if (field.isString) {
                    val tmpVal = StringBuilder()
                    var i = 0
                    while (i < binString.length) {
                        tmpVal.append(("0" + binString.substring(i, i + 8)).toInt(2).toChar())
                        i += 8
                    }
                    val `val` = tmpVal.toString()
                    field.setValue(`val`)
                } else if (field.isHexString) {
                    val tmpVal = StringBuilder()
                    var i = 0
                    while (i < binString.length) {
                        tmpVal.append(String.format("%02X", ("0" + binString.substring(i, i + 8)).toInt(2)))
                        i += 8
                    }
                    val `val` = tmpVal.toString()
                    field.setValue(`val`)
                } else if (binString.length <= 4 || binString.contains("0")) {
                    // experiment with unavailable: any field >= 5 bits whose value contains only 1's
                    val `val`: Long // long to avoid craze overflows with 0x8000 ofsets

                    if (field.isSigned && binString.startsWith("1")) {
                        // ugly method: flip bits, add a minus in front and subtract one
                        `val` = ("-" + binString.replace('0', 'q').replace('1', '0').replace('q', '1')).toLong(2) - 1
                    } else {
                        `val` = ("0" + binString).toLong(2)
                    }

                    //MainActivity.debug("Value of " + field.getFromIdHex() + "." + field.getResponseId() + "." + field.getFrom()+" = "+val);
                    //MainActivity.debug("Fields: onMessageCompleteEvent > "+field.getSID()+" = "+val);

                    // update the value of the field. This triggers updating all of all listeners of that field
                    field.setValue(`val`.toDouble())
                } else {
                    field.setValue(Double.NaN)
                }

                // do field logging
                if (MainActivity.fieldLogMode) FieldLogger.instance.log(field.debugValue)
            } catch (e: Exception) {
                MainActivity.debug("Message.onMessageCompleteEventField: Exception:")
                MainActivity.debug(e.message)
                // ignore
            }
        }
        // update the fields last request date
        field.updateLastRequest()
    }


    private val asBinaryString: String
        /* --------------------------------
              * Some utilities
              \ ------------------------------ */
        get() {
            val result = StringBuilder()
            if (!this.isError) {
                var i = 0
                while (i < data!!.length) {
                    try {
                        result.append(String.format("%8s", Integer.toBinaryString(data.substring(i, i + 2).toInt(16) and 0xFF)).replace(' ', '0'))
                    } catch (e: Exception) {
                        // do nothing
                    }
                    i += 2
                }
            }
            return result.toString()
        }
}
