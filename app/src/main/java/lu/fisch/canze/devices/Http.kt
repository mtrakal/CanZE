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
package lu.fisch.canze.devices

import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Message

class Http : Device() {
    private var urlLeader: String? = null

    @Throws(InterruptedException::class)
    override fun join() {
        pollerThread?.join()
    }

    private fun sendAndWaitForAnswer(command: String?, waitMillis: Int, timeout: Int): String {
        val result: String

        try {
            result = httpGet(urlLeader + command)
            //MainActivity.debug("Http: jsonLineResult:" + jsonLine);
            if (result.compareTo("") == 0) {
                return "-E-result from httpGet empty"
            }

            if (result.compareTo("") == 0) {
                MainActivity.debug("Http: getMessageResult is empty")
                return "-E-result from json element R empty"
            }

            if (result.substring(0, 1).compareTo("-") == 0) {
                MainActivity.debug("Http: getMessageResult is an error or warning")
                return result
            }
        } catch (e: Exception) {
            MainActivity.debug("Http: Exception")
            return "-E-Exception"
        }
        return result
    }

    private fun httpGet(urlString: String?): String {
        try {
            // MainActivity.debug("Http: httpGet url:" + urlString);
            val url = URL(urlString)
            val urlConnection = url.openConnection() as HttpURLConnection
            try {
                urlConnection.connectTimeout = 10000
                // MainActivity.debug("Http: httpGet start connection and get result");
                val ips = urlConnection.getInputStream()
                // MainActivity.debug("Http: httpGet ips opened");
                val `in` = BufferedInputStream(ips)
                // MainActivity.debug("Http: httpGet in opened");
                val reader = BufferedReader(InputStreamReader(`in`))
                var st: String?
                val stringBuilder = StringBuilder(200)
                while ((reader.readLine().also { st = it }) != null) {
                    // MainActivity.debug("Http: httpGet append " + st);
                    stringBuilder.append(st)
                }
                // MainActivity.debug("Http: httpGet return " + stringBuilder.toString());
                return stringBuilder.toString()
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                urlConnection.disconnect()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return ""
    }

    override fun requestFreeFrame(frame: Frame): Message {
        // build the command string to send to the remote device
        // CanSee maintains a table of all received free frames and immediately responds with
        // the last known frame
        val command = "g" + frame.fromIdHex
        return responseToMessage(frame, command, TIMEOUT_DUMMMY)
    }

    override fun requestIsoTpFrame(frame: Frame): Message {
        // build the command string to send to the remote device
        // Note that all ISOTP handling is done by the CanSee device
        val command = "i" + frame.fromIdHex + "," + frame.requestId + "," + frame.responseId
        return responseToMessage(frame, command, TIMEOUT_DUMMMY)
    }


    private fun responseToMessage(frame: Frame, command: String?, timeout: Int): Message {
        // convert CanSee output to a Message object
        MainActivity.debug("Http.rtm.send [" + command + "]")
        val text = sendAndWaitForAnswer(command, 0, timeout) // send and wait for an answer, no delay
        MainActivity.debug("Http.rtm.receive [" + text + "]")
        if (text.length == 0) {
            return Message(frame, "-E-Http.rtm.empty", true)
        }

        // split up the fields
        val pieces: Array<String?> = text.trim { it <= ' ' }.split(",".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
        if (pieces.size < 2) {
            MainActivity.debug("Http.rtm.nocomma [" + text + "]")
            return Message(frame, "-E-Http.rtm.nocomma:" + text, true)
        }

        val id: Int
        try {
            id = pieces[0]!!.trim { it <= ' ' }.toInt(16)
        } catch (e: NumberFormatException) {
            MainActivity.debug("Http.rtm.Nan [" + text + "]")
            return Message(frame, "-E-Http.rtm.Nan:" + text, true)
        }

        if (id != frame.fromId) {
            MainActivity.debug("Http.rtm.diffid [" + text + "]")
            return Message(frame, "-E-Http.rtm.diffid:" + text, true)
        }

        return Message(frame, pieces[1]!!.trim { it <= ' ' }.lowercase(Locale.getDefault()), false)
    }

    override fun initDevice(toughness: Int): Boolean {
        return initDevice(toughness, 1)
    }

    override fun initDevice(toughness: Int, retries: Int): Boolean {
        urlLeader = MainActivity.getBluetoothDeviceAddress() + "?command="
        if (BuildConfig.BRANCH == "master") {
            sendAndWaitForAnswer("n110,0", 0, TIMEOUT_DUMMMY) // disable all serial when on master branch
            sendAndWaitForAnswer("n114,0", 0, TIMEOUT_DUMMMY) // disable all debugging when on master branch
        } else {
            sendAndWaitForAnswer("n110,1", 0, TIMEOUT_DUMMMY) // enable all serial
            sendAndWaitForAnswer("n114,f6", 0, TIMEOUT_DUMMMY) // enable all default debugging
        }
        lastInitProblem = ""
        return true
    }

    companion object {
        private const val TIMEOUT_DUMMMY = 0
    }
}
