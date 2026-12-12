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
package lu.fisch.canze.actors

import java.util.Calendar
import java.util.Locale
import lu.fisch.canze.classes.trimControlChars

/**
 * Frame
 */
class Frame(fromId: Int, interval: Int, sendingEcu: Ecu?, responseId: String?, containingFrame: Frame?) {
    // A frame is one of
    // - a representation of a free frame floating on the bus (Ph1 only). Though we do not use the
    //   term "packet" like in ethernet, it's totally equivalent. Size is max 8 bytes
    //   A free frame is identified by an ID below 0x700, at least on Ph1. We have not detected yet
    //   accessible free frames on Ph2.
    // - an ISOTP formatted frame, which can (not need) consist of more than one "packet". ISOTP
    //   carries out sequencing, (dis)assembly and flow control
    //   ISOTP frames are almost exclusively use for "request-response" traffic, meant for
    //   diagnstic tools. Since the ID of many ISOTP frames are the same (in principle, all ECUs
    //   have one rc and one tx ID only), sub-frames are defined for each single ISOTP frames.
    //   An ISOTP sub-frame is identified by an ID and a response string.
    // A frames is the basic unit of communication. A frame is received from the car or potentially
    // send to the car. Once a frame is received, it's content is stored in a Message, which is
    // processed further down the line.
    // A frame usually contains one or more Fields.
    @JvmField
    val fromId: Int

    @JvmField
    val responseId: String?
    val sendingEcu: Ecu?
    val allFields: ArrayList<Field> = ArrayList()
    val queriedFields: ArrayList<Field?> = ArrayList<Field?>()

    @JvmField
    val containingFrame: Frame?

    var interval: Int // in ms
    var lastRequest: Long = 0
        private set

    init {
        this.fromId = fromId
        this.interval = interval
        this.sendingEcu = sendingEcu
        this.responseId = if (responseId == null) null else responseId.lowercase(Locale.getDefault())
        this.containingFrame = containingFrame
    }

    /* --------------------------------
     * Scheduling
     * ------------------------------ */
    fun updateLastRequest() {
        lastRequest = Calendar.getInstance().timeInMillis
    }

    fun isDue(referenceTime: Long): Boolean = lastRequest + interval < referenceTime

    val isIsoTp: Boolean
        get() = // if (this.responseId == null) return false;
            // return !responseId.trim().isEmpty();
            (fromId >= 0x700 && fromId != 0x801) // All 29 bits and the VFC is considered ISOTP too

    val fromIdHex: String
        get() = String.format(if (this.isExtended) "%08x" else "%03x", fromId)

    val fromIdHexLSB: String
        get() = String.format(if (this.isExtended) "%06x" else "%03x", fromId and 0xffffff)
    val fromIdHexMSB: String
        get() = String.format("%02x", (fromId and 0x1f000000) shr 24)

    val rID: String
        get() { // RID is the from ID, plus the response ID (for ISOTP)
            if (responseId != null && !responseId.trimControlChars().isEmpty()) {
                return (this.fromIdHex + "." + responseId.trimControlChars()).lowercase(Locale.getDefault())
            } else {
                return (this.fromIdHex).lowercase(Locale.getDefault())
            }
        }

    // the ECU the frame was made for first: an ECU missing from the car's table (DDT definitions,
    // R-Link on a Ph1) was sent to header 000 and never answered
    private val toId: Int
        get() = (sendingEcu ?: Ecus.instance.getByFromId(fromId))?.toId ?: 0

    val toIdHex: String
        get() = String.format(if (this.isExtended) "%08x" else "%03x", this.toId)

    val toIdHexLSB: String
        get() = String.format(if (this.isExtended) "%06x" else "%03x", this.toId and 0xffffff)

    val toIdHexMSB: String
        get() = String.format("%02x", (this.toId and 0x1f000000) shr 24)

    val isExtended: Boolean
        get() = // 0-6ff = free frame
            // 700-7ff = 11 bits ISOTP
            // 800 = VFC
            // 801 = FFC
            // 802-FFF = reserved
            // 1000-1FFFFFFF = 29 bits ISOTP
            // We are ignoring the possibility for sub 1000 29 bits for now
            (fromId >= 0x1000)

    fun addField(field: Field) {
        this.allFields.add(field)
    }

    fun addQueriedField(field: Field?) {
        this.queriedFields.add(field)
    }

    fun removeQueriedField(field: Field?) {
        this.queriedFields.remove(field)
    }

    val requestId: String
        get() {
            if (responseId.isNullOrEmpty()) return ("")
            val tmpChars = responseId.toCharArray()
            tmpChars[0] -= 0x04.toChar().code
            return String(tmpChars)
        }
}
