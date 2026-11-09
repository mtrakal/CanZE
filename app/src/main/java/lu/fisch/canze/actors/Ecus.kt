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
import lu.fisch.canze.classes.AppToast
import lu.fisch.canze.classes.Crashlytics
import lu.fisch.canze.classes.trimControlChars
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.messages.MessageLevel

/**
 * Ecus
 */
class Ecus private constructor() {
    val allEcus: ArrayList<Ecu> = ArrayList<Ecu>()

    init {
        load()
    }

    // package-private for SpringAssetsTest
    fun fillOneLine(line: String) {
        var line = line
        if (line.contains("#")) line = line.substring(0, line.indexOf('#'))
        // Get all tokens available in line
        val tokens: Array<String?> = line.split(",".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
        if (tokens.size == 10) {
            // Create a new field object and fill his  data
            val ecu = Ecu(
                tokens[0]!!.trimControlChars(), // name
                tokens[1]!!.trimControlChars().toInt(), // Renault ID
                tokens[2]!!.trimControlChars(), // Network
                tokens[3]!!.trimControlChars().toInt(16), // From ID
                tokens[4]!!.trimControlChars().toInt(16), // To ID
                tokens[5]!!.trimControlChars(), // Mnemonic
                tokens[6]!!.trimControlChars(), // Aliases, semicolon separated
                tokens[7]!!.trimControlChars(), // GetDtc responseIDs, semicolon separated
                tokens[8]!!.trimControlChars(), // start Diagnotic sessioncommand
                tokens[9]!!.trimControlChars().compareTo("1") == 0, // Session required
            )
            // add the field to the list of available fields
            add(ecu)
            AppLog.d("ecu:" + tokens[5]!!.trimControlChars())
        }
    }

    private fun fillFromAsset(assetName: String?) {
        // Read text from asset
        val bufferedReader = AssetLoadHelper.getBufferedReaderFromAsset(assetName)
        if (bufferedReader == null) {
            AppToast.toast(MessageLevel.ALWAYS, "Can't access asset " + assetName)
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
        allEcus.clear()
        if (assetName == "") {
            fillFromAsset(this.defaultAssetName)
        } else {
            fillFromAsset(assetName)
        }
    }

    fun add(ecu: Ecu?) {
        allEcus.add(ecu!!)
    }

    fun getByMnemonic(mnemonic: String): Ecu? {
        for (ecu in this.allEcus) {
            if (ecu.mnemonic == mnemonic || (mnemonic != null && ecu.aliases.contains(mnemonic) == true)) return ecu
        }
        return null
    }

    private fun getByRenaultId(renaultId: Int): Ecu? { // public
        for (ecu in this.allEcus) {
            if (ecu.renaultId == renaultId) return ecu
        }
        return null
    }

    fun getByFromId(fromId: Int): Ecu? {
        for (ecu in this.allEcus) {
            if (ecu.fromId == fromId) return ecu
        }
        return null
    }

    private fun getByToId(toId: Int): Ecu? { // public
        for (ecu in this.allEcus) {
            if (ecu.toId == toId) return ecu
        }
        return null
    }

    private val defaultAssetName: String
        get() = CarInfo.assetPrefix + "_Ecus.csv"

    companion object {
        private var holder: Ecus? = null

        @JvmStatic
        val instance: Ecus
            get() = holder ?: Ecus().also { holder = it }
    }
}
