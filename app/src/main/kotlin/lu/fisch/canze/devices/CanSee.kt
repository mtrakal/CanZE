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

import java.io.IOException
import java.util.Calendar
import java.util.Locale
import lu.fisch.canze.BuildConfig
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Message
import lu.fisch.canze.bluetooth.BluetoothManager
import lu.fisch.canze.classes.trimControlChars
import lu.fisch.canze.data.connection.AppConnectionRestart
import lu.fisch.canze.domain.connection.ConnectionRestart
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.AppMessages
import lu.fisch.canze.domain.messages.UserMessages

/**
 * Created by robertfisch on 07.09.2015.
 */
class CanSee @JvmOverloads constructor(
    private val bluetooth: BluetoothManager,
    logger: Logger = AppLog,
    messages: UserMessages = AppMessages,
    connectionRestart: ConnectionRestart = AppConnectionRestart,
) : Device(logger, messages, connectionRestart) {
    private var wrongCount = 0

    // the connection is the classic Bluetooth one, set up by the ConnectionManager
    override fun usesBluetoothManager(): Boolean = true

    override val isConnected: Boolean
        get() = bluetooth.isConnected

    override fun disconnect() = bluetooth.disconnect()

    // the actual filter
    // private int fieldIndex = 0;
    // the thread that polls the data to the stack
    // send a command and wait for an answer
    private fun sendAndWaitForAnswer(command: String?, waitMillis: Int, timeout: Int): String {
        // empty incoming buffer. This is necessary to ensure things get not horribly out of sync
        try {
            while (bluetooth.available() > 0) {
                bluetooth.read()
            }
        } catch (e: IOException) {
            // ignore
        }
        // send the command
        if (command != null) {
            // prefix fir EOM to make sure the previous command is done!
            // BluetoothManager.getInstance().write("\r\n"+command + "\r\n");
            bluetooth.write(command + "\n")
        }
        // logger.d("Send > "+command);
        // wait if needed
        if (waitMillis > 0) {
            try {
                Thread.sleep(waitMillis.toLong())
            } catch (e: InterruptedException) {
                e.printStackTrace()
            }
        }
        // init the buffer
        var stop = false
        // Do not use StringBuilder as it's not thread safe
        // StringBuilder readBuffer = new StringBuilder();
        val readBuffer = StringBuilder()
        // wait for answer
        val start = Calendar.getInstance().timeInMillis
        var runtime: Long = 0
        while (!stop && runtime < timeout) {
            // logger.d("Delta = "+(Calendar.getInstance().getTimeInMillis()-start));
            try {
                if (bluetooth.available() > 0) { // read a byte
                    val data = bluetooth.read()
                    // logger.d("Received byte:" + Integer.toHexString(data));
                    if (data != -1) { // if it is a real one
                        val ch = data.toChar() // convert it to a character
                        if (ch == EOM) { // stop if we reached the end or if no more data is available
                            stop = true
                        } else {
                            // add it to the readBuffer
                            readBuffer.append(ch)
                        }
                    }
                    // } else {
                    //    //stop = true;
                }
            } catch (e: IOException) {
                e.printStackTrace()
            }
            runtime = Calendar.getInstance().timeInMillis - start
        }
        // logger.d("Recv < " + readBuffer + ", runtime:" + runtime);
        return readBuffer.toString().replace("\\s".toRegex(), "") // all whitespace is removed
    }

    override fun requestFreeFrame(frame: Frame): Message {
        // build the command string to send to the remote device
        // CanSee maintains a table of all received free frames and immediately responds with
        // the last known frame
        val command = "g" + frame.fromIdHex
        return responseToMessage(frame, command, TIMEOUT_FREE)
    }

    override fun requestIsoTpFrame(frame: Frame): Message {
        // build the command string to send to the remote device
        // Note that all ISOTP handling is done by the CanSee device
        val command = "i" + frame.fromIdHex + "," + frame.requestId + "," + frame.responseId
        return responseToMessage(frame, command, TIMEOUT_ISO)
    }

    private fun responseToMessage(frame: Frame, command: String?, timeout: Int): Message {
        // convert CanSee output to a Message object
        logger.d("CanSee.rtm.send [" + command + "]")
        val text = sendAndWaitForAnswer(command, 0, timeout) // send and wait for an answer, no delay
        logger.d("CanSee.rtm.receive [" + text + "]")
        if (text.length == 0) {
            // wrongCount++;
            if (wrongCount > WRONG_THRESHOLD) {
                wrongCount = 0
                (Thread(Runnable { connectionRestart.restart() })).start()
            }
            return Message(frame, "-E-CanSee.rtm.empty", true)
        }

        // split up the fields
        val pieces: Array<String?> = text.trimControlChars().split(",".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
        if (pieces.size < 2) {
            logger.d("CanSee.rtm.nocomma [" + text + "]")
            return Message(frame, "-E-CanSee.rtm.nocomma:" + text, true)
        }

        val id: Int
        try {
            id = pieces[0]!!.trimControlChars().toInt(16)
        } catch (e: NumberFormatException) {
            logger.d("CanSee.rtm.Nan [" + text + "]")
            return Message(frame, "-E-CanSee.rtm.Nan:" + text, true)
        }

        if (id != frame.fromId) {
            logger.d("CanSee.rtm.diffid [" + text + "]")
            return Message(frame, "-E-CanSee.rtm.diffid:" + text, true)
        }

        wrongCount = 0
        return Message(frame, pieces[1]!!.trimControlChars().lowercase(Locale.getDefault()), false)
    }

    override fun initDevice(toughness: Int): Boolean = initDevice(toughness, 1)

    override fun initDevice(toughness: Int, retries: Int): Boolean {
        if (BuildConfig.BRANCH == "master" || !BuildConfig.DEBUG) {
            sendAndWaitForAnswer("n110,0", 0, TIMEOUT_FREE) // disable all serial when on master branch
            sendAndWaitForAnswer("n114,0", 0, TIMEOUT_FREE) // disable all debugging when on master branch
        } else {
            sendAndWaitForAnswer("n110,0", 0, TIMEOUT_FREE) // enable all serial
            sendAndWaitForAnswer("n114,fe", 0, TIMEOUT_FREE) // enable all default debugging, except reception of free frames
        }
        lastInitProblem = ""
        return true
    }

    companion object {
        // *** needed by the "reader" part
        // private String buffer = "";
        // private final String separator = "\n";
        // If there are more than WRONG_THRESHOLD empty answer strings (meaning either just
        // EOM as answer or no answer in TIMEOUT milliseconds, Bluetooth will be restarted
        private const val WRONG_THRESHOLD = 20

        // define the timeout we may wait to get an answer
        private const val TIMEOUT_FREE = 250
        private const val TIMEOUT_ISO = 1000

        // define End Of Message for this type of reader
        private const val EOM = '\n'
    }
}
