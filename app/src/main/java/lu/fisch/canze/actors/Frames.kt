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

import java.io.IOException
import java.util.Locale
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.classes.AppStrings
import lu.fisch.canze.classes.AppToast
import lu.fisch.canze.classes.Crashlytics
import lu.fisch.canze.classes.trimControlChars
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.messages.MessageLevel

/**
 * Frames
 */
class Frames private constructor() {
    val allFrames: ArrayList<Frame?> = ArrayList<Frame?>()

    init {
        load()
    }

    // package-private for SpringAssetsTest
    fun fillOneLine(line: String) {
        var line = line
        if (line.contains("#")) line = line.substring(0, line.indexOf('#'))
        // Get all tokens available in line
        val tokens: Array<String?> = line.split(",".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
        if (tokens.size == 4) {
            // Create a new field object and fill his  data
            val ecu: Ecu? = Ecus.instance.getByMnemonic(tokens[FRAME_ECU]!!.trimControlChars())
            if (ecu == null) {
                AppLog.d("Ecu does not exist:'" + tokens[FRAME_ECU]!!.trimControlChars() + "'")
            } else {
                val frameId = tokens[FRAME_ID]!!.trimControlChars().toInt(16)
                val interval = if (CarInfo.car == CarInfo.CAR_ZOE_Q210.toInt() ||
                    CarInfo.car == CarInfo.CAR_ZOE_R240.toInt()
                ) {
                    tokens[FRAME_INTERVAL_ZOE]!!.trimControlChars()
                        .toInt(10)
                } else {
                    tokens[FRAME_INTERVAL_FLUKAN]!!.trimControlChars().toInt(10)
                }
                var frame = getById(frameId)
                if (frame == null) {
                    frame = Frame(
                        frameId,
                        interval,
                        ecu,
                        null,
                        null,
                    )
                } else {
                    frame.interval = interval
                }
                // add the field to the list of available fields
                add(frame)
            }
        }
    }

    private fun fillFromAsset(assetName: String?) {
        // Read text from asset
        val bufferedReader = AssetLoadHelper.getBufferedReaderFromAsset(assetName)
        if (bufferedReader == null) {
            AppToast.toast(MessageLevel.ALWAYS, AppStrings.getStringSingle(R.string.format_NoAsset), assetName)
            return
        }
        try {
            var line: String?
            while ((bufferedReader.readLine().also { line = it }) != null) fillOneLine(line!!)
            bufferedReader.close()
        } catch (e: IOException) {
            Crashlytics.logException(e)
        }
    }

    @JvmOverloads
    fun load(assetName: String = "") {
        allFrames.clear()
        if (assetName == "") {
            fillFromAsset(this.defaultAssetName)
        } else {
            fillFromAsset(assetName)
        }
    }

    fun load(ecu: Ecu) {
        if (ecu.fromId != 0x801) { // for all but the Free Frame ECU, just load it's diagnostic frame. Sub-frames will be created automatically for each field
            allFrames.clear()
            val frame = Frame(
                ecu.fromId,
                0,
                ecu,
                null,
                null,
            )
            // add the field to the list of available fields
            add(frame)
        } else { // for the FCC, load all Free Frames
            this.load(CarInfo.assetPrefix + "FFC_FramesPh1.csv")
        }
    }

    fun add(frame: Frame?) {
        allFrames.add(frame)
    }

    fun get(position: Int): Frame? = allFrames.get(position)

    // Lint mark as can be private so probably never used externally
    fun getById(id: Int): Frame? {
        for (i in allFrames.indices) {
            val frame = allFrames.get(i)
            if (frame != null && frame.fromId == id && frame.responseId == null) return frame
        }
        return null
    }

    fun getById(id: Int, responseId: String): Frame? {
        for (i in allFrames.indices) {
            val frame = allFrames.get(i)
            if (frame != null && frame.fromId == id && frame.responseId != null) {
                if (frame.responseId.compareTo(responseId.lowercase(Locale.getDefault())) == 0) return frame
            }
        }
        return null
    }

    private val defaultAssetName: String
        get() {
            // note - we might ditch non-alt mode. I doubt if it's worth the effort for CanSee dongle only
            if (CarInfo.isZOE) {
                if (CanZeApplication.container.appState.altFieldsMode) {
                    return CarInfo.assetPrefix + "_FramesAlt.csv"
                }
            }
            return CarInfo.assetPrefix + "_Frames.csv"
        }

    companion object {
        private const val FRAME_ID = 0 // to be stated in HEX, no leading 0x
        private const val FRAME_INTERVAL_ZOE = 1 // decimal
        private const val FRAME_INTERVAL_FLUKAN = 2 // decimal, deprecated
        private const val FRAME_ECU = 3 // double

        private var holder: Frames? = null

        @JvmStatic
        val instance: Frames
            get() = holder ?: Frames().also { holder = it }
    }
}
