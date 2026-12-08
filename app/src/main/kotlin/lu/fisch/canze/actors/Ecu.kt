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

/**
 * ECU
 */
class Ecu(
    @JvmField val name: String,
    @JvmField val renaultId: Int, // single letter network names, semicolon separated, V, M, O, E
    val networks: String,
    fromId: Int,
    toId: Int,
    mnemonic: String,
    aliases: String,
    getDtcs: String,
    startDiag: String,
    sessionRequired: Boolean,
) {
    @JvmField
    val fromId: Int
    val toId: Int

    @JvmField
    val mnemonic: String

    @JvmField
    val aliases: String // semicolon separated

    @JvmField
    val getDtcs: String // semicolon separated

    @JvmField
    val startDiag: String

    @JvmField
    val sessionRequired: Boolean

    var fields: Fields? = null

    init {
        this.fromId = fromId
        this.toId = toId
        this.mnemonic = mnemonic
        this.aliases = aliases
        this.getDtcs = getDtcs
        this.startDiag = startDiag
        this.sessionRequired = sessionRequired
    }

    val hexFromId: String
        get() = Integer.toHexString(fromId)

    val hexToId: String
        get() = Integer.toHexString(toId)
}
