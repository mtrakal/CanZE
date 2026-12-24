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

import java.util.Calendar
import java.util.Collections
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.actors.Field
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Message
import lu.fisch.canze.actors.VirtualField
import lu.fisch.canze.bluetooth.BluetoothManager
import lu.fisch.canze.data.connection.AppConnectionRestart
import lu.fisch.canze.database.CanzeDataSource
import lu.fisch.canze.domain.connection.ConnectionRestart
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.AppMessages
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.messages.UserMessage
import lu.fisch.canze.domain.messages.UserMessages

/**
 * This class defines an abstract device. It has to manage the device related
 * decoding of the incoming data as well as the data flow to the device or
 * whatever is needed to "talk" to it.
 *
 *
 * Created by robertfisch on 07.09.2015.
 */
// the logger is injected; subclasses pass theirs on (default: AppLog)
abstract class Device(
    protected val logger: Logger = AppLog,
    protected val messages: UserMessages = AppMessages,
    protected val connectionRestart: ConnectionRestart = AppConnectionRestart,
) {
    private val minIntervalMultiplicator = 1.3
    private val maxIntervalMultiplicator = 2.5
    var intervalMultiplicator: Double = minIntervalMultiplicator
    private var deviceIsInitialized = false // if true initConnection will only start a new pollerthread

    /* ----------------------------------------------------------------
     * Attributes
     \ -------------------------------------------------------------- */

    /**
     * A device will "monitor" or "request" a given number of fields from
     * the connected CAN-device, so this is the list of all fields that
     * have to be read and updated.
     */
    protected val fields: ArrayList<Field> = ArrayList<Field>()

    /**
     * Runs after [clearFields] dropped the activity fields. The polling flows of the screens live
     * longer than the activity (a rotation, a pause) and register their fields once: they need to
     * hear that the fields are gone to register them again.
     */
    @Volatile
    var onFieldsCleared: (() -> Unit)? = null

    /**
     * Some fields will be custom, activity based
     */
    private val activityFieldsScheduled = ArrayList<Field>()
    private val activityFieldsAsFastAsPossible = ArrayList<Field>()

    /**
     * Some other fields will have to be queried anyway,
     * such as e.g. the speed --> safe mode driving
     */
    private val applicationFields = ArrayList<Field>()

    /**
     * The index of the actual field to query.
     * Loops over ther "fields" array
     */
    // protected int fieldIndex = 0;
    private var activityFieldIndex = 0

    @Volatile
    internal var isPollerActive = false

    /** The one poller that may poll; an older one still blocked in a dongle read quits when it returns. */
    @Volatile
    var pollerThread: Thread? = null
    private val pollerLock = Any()

    /**
     * lastInitProblem should be filled with a descriptive problem description by the initDevice implementation. In normal operation we don't care
     * because a device either initializes or not, but for testing a new device this can be very helpful.
     */
    @JvmField
    var lastInitProblem: String = ""

    /* ----------------------------------------------------------------
     * Connection. By default a device talks through the BluetoothManager. Devices with their
     * own transport (USB, WiFi) override these.
     \ -------------------------------------------------------------- */

    /**
     * @return true if the connection is set up and torn down by the BluetoothManager
     */
    open fun usesBluetoothManager(): Boolean = true

    open val isConnected: Boolean
        get() = BluetoothManager.instance.isConnected

    /**
     * Open a connection that is not managed by the BluetoothManager. Blocking, never call this
     * from the UI thread.
     */
    open fun connect(): Boolean = this.isConnected

    open fun disconnect() {
        BluetoothManager.instance.disconnect()
    }

    /* ----------------------------------------------------------------
     * Abstract methods (to be implemented in each "real" device)
     \ -------------------------------------------------------------- */

    /**
     * A device may need some initialisation before data can be requested.
     */
    fun initConnection() {
        logger.i("Device.initConnection: start")

        if (this.isConnected) {
            logger.i("Device.initConnection: device is connected")
            // make sure we only have one poller task, also when two threads connect at once
            // (a separate lock: the poller itself holds the device lock while it talks to the dongle)
            synchronized(pollerLock) {
                // a poller that returned early (stopped) may not have freed the slot
                if (pollerThread?.isAlive != true) {
                    logger.i("Device.initConnection: starting new poller")
                    // post a task to the UI thread
                    this.isPollerActive = true

                    val r = Runnable {
                        // if the device has been initialised and we got an answer
                        // TOUGHNESS_NONE does basically nothing
                        if (initDevice(if (deviceIsInitialized) TOUGHNESS_NONE else TOUGHNESS_HARD)) {
                            deviceIsInitialized = true
                            while (isCurrentPoller()) {
                                // logger.i("Device: inside poller thread");
                                if (applicationFields.size + activityFieldsScheduled.size + activityFieldsAsFastAsPossible.size == 0 ||
                                    !this@Device.isConnected
                                ) {
                                    // logger.i("Device.poller: no work");
                                    try {
                                        if (this@Device.isPollerActive) {
                                            Thread.sleep(1000)
                                        } else {
                                            return@Runnable
                                        }
                                    } catch (e: Exception) {
                                        // ignore a sleep exception
                                    }
                                } else {
                                    if (this@Device.isPollerActive) {
                                        logger.d("Device.poller: Doing next query")
                                        queryNextFilter()
                                    } else {
                                        return@Runnable
                                    }
                                }
                            }
                            logger.i("Device.poller stopped")
                            releasePoller()
                        } else {
                            logger.w("Device.poller: initDevice failed")
                            deviceIsInitialized = false
                            // first check if we have not yet been killed (or replaced)!
                            val restart = isCurrentPoller()
                            // free the slot before the restart starts the next poller: clearing it after
                            // that would lose the new poller and the next initConnection would start another
                            releasePoller()
                            if (restart) {
                                logger.i("Device.poller: restarting Bluetooth")
                                // drop the connection (keeping the registered fields) and try again
                                Thread { connectionRestart.restart() }.start()
                            }
                        }
                    }
                    pollerThread = Thread(r)
                    // start the thread
                    pollerThread?.start()
                } // never mind, the BT is active, and the poller thread is running. Nothing to do
            }
        } else {
            logger.i("Device.initConnection: device is not connected")
            if (pollerThread?.isAlive == true) {
                logger.i("Device.initConnection: stopping poller")
                stopAndJoin()
            }
        }
    }

    /** True while the calling thread is the poller that should run. */
    private fun isCurrentPoller() = isPollerActive && pollerThread === Thread.currentThread()

    /** The calling poller ends: frees the slot unless a newer poller took it already. */
    private fun releasePoller() = synchronized(pollerLock) {
        if (pollerThread === Thread.currentThread()) pollerThread = null
    }

    fun injectRequest(sid: String): Message? {
        val field = Fields.instance.getBySID(sid)
        if (field == null) return null
        return injectRequest(field.frame)
    }

    // stop the poller and request a frame (new!)
    fun injectRequest(frame: Frame?): Message? {
        if (frame == null) return null
        // stop the poller and wait for it to become inactive
        stopAndJoin()

        val message = requestFrame(frame)

        // restart the poller
        initConnection()

        // return the captured message
        return message
    }

    // stop the poller and request multiple frames (new!)
    fun injectRequests(frames: Array<Frame?>): Message? = injectRequests(frames, false, false)

    // stop the poller and request multiple frames (new!)
    // this variant will be very useful for ie LoadAllData
    fun injectRequests(frames: Array<Frame?>, stopOnError: Boolean, callOnMessageComplete: Boolean): Message? {
        // stop the poller and wait for it to become inactive
        stopAndJoin()

        var message: Message? = null
        for (frame in frames) {
            if (frame != null) {
                message = requestFrame(frame)
                if (stopOnError && (message == null || message.isError)) break
                if (message != null && callOnMessageComplete) {
                    if (!message.isError) {
                        message.onMessageCompleteEvent()
                    } else {
                        message.onMessageIncompleteEvent()
                    }
                }
            }
        }

        // restart the poller
        initConnection()

        // return the last captured message
        return message
    }

    // query the device for the next filter
    private fun queryNextFilter() {
        if (applicationFields.size + activityFieldsScheduled.size + activityFieldsAsFastAsPossible.size > 0) {
            try {
                val field = this.nextField

                if (field == null) {
                    // logger.d("Device: got no next field --> sleeping");
                    // no next field ---> sleep
                    try {
                        Thread.sleep(200)
                    } catch (e: Exception) {
                        // ignore a sleep exception
                    }
                } else {
                    // long start = Calendar.getInstance().getTimeInMillis();
                    // logger.d("Device: queryNextFilter: " + field.getSID());
                    CanZeApplication.container.debugConsole?.dropDebugMessage(field.sID)

                    // get the data
                    var message = requestNonNullFrame(field.frame)

                    // test if we got something
                    if (!message.isError) {
                        CanZeApplication.container.debugConsole?.appendDebugMessage("ok")
                        // trigger the compete event of the message. It will update all fields linked to it's corresponding frame
                        message.onMessageCompleteEvent()
                        if (field.getInterval() == INTERVAL_ONCE) {
                            removeActivityField(field)
                        }
                    } else {
                        if (message.isError7f) {
                            message.onMessageIncompleteEvent()
                            return
                        }
                        // one plain retry
                        CanZeApplication.container.debugConsole?.appendDebugMessage("...")
                        message = requestNonNullFrame(field.frame)
                        if (!message.isError) {
                            CanZeApplication.container.debugConsole?.appendDebugMessage("ok")
                            message.onMessageCompleteEvent()
                            if (field.getInterval() == INTERVAL_ONCE) {
                                removeActivityField(field)
                            }
                        } else {
                            if (message.isError7f) {
                                message.onMessageIncompleteEvent()
                                return
                            }
                            CanZeApplication.container.debugConsole?.appendDebugMessage("fail")
                            // failed after single retry. Mark underlying fields as updated to avoid
                            // queue clogging. The frame will have to get back to the end of the queue
                            message.onMessageIncompleteEvent()
                            // reset if something went wrong ...
                            // ... but only if we are not asked to stop!
                            if (this.isConnected) {
                                logger.d("Device.queryNextFilter: Re-initializing")
                                // medium reset (toughness 1, 2 retries); only when it fails, the next poller start resets hard (atz)
                                deviceIsInitialized = initDevice(TOUGHNESS_MEDIUM, 2)
                            }
                        }
                    }
                }
            } // if any error occures, reset the fieldIndex
            catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private val nextField: Field?
        get() {
            val referenceTime = Calendar.getInstance().timeInMillis

            synchronized(fields) {
                if (applicationFields.size > 0) {
                    // get the first field (the one with the smallest lastRequest time
                    val field = Collections.min(applicationFields) { lhs, rhs ->
                        (lhs.lastRequest + lhs.getInterval() - (rhs.lastRequest + rhs.getInterval())).toInt()
                    }

                    // return it's index in the global registered field array
                    if (field.isDue(referenceTime)) {
                        // logger.d(Calendar.getInstance().getTimeInMillis()/1000.+" > Chosing: "+field.getSID());
                        logger.d("Device.getNextField (" + pollerThread?.id + "): applicationFields, " + field.sID)
                        return field
                    }
                }
                // take the next custom field
                if (activityFieldsScheduled.size > 0) {
                    // get the first field (the one with the smallest lastRequest time
                    val field =
                        Collections.min<Field>(
                            activityFieldsScheduled,
                            object : Comparator<Field> {
                                override fun compare(lhs: Field, rhs: Field): Int = (lhs.lastRequest + lhs.getInterval() - (rhs.lastRequest + rhs.getInterval())).toInt()
                            },
                        )

                    // return it's index in the global registered field array
                    if (field.isDue(referenceTime)) {
                        // logger.d(Calendar.getInstance().getTimeInMillis()/1000.+" > Chosing: "+field.getSID());
                        logger.d("Device.getNextField (" + pollerThread?.id + "): activityFieldsScheduled, " + field.sID)
                        return field
                    }
                }

                if (activityFieldsAsFastAsPossible.size > 0) {
                    activityFieldIndex = (activityFieldIndex + 1) % activityFieldsAsFastAsPossible.size
                    val field = activityFieldsAsFastAsPossible.get(activityFieldIndex)
                    logger.d("Device.getNextField (" + pollerThread?.id + "): activityFieldsAsFastAsPossible, " + field.sID)
                    return field
                }

                logger.d(
                    "Device.getNextField (" + pollerThread?.id + "): empty:" + applicationFields.size + " / " + activityFieldsScheduled.size + " / " +
                        activityFieldsAsFastAsPossible.size,
                )
                return null
            }
        }

    @Throws(InterruptedException::class)
    open fun join() {
        pollerThread?.join()
    }

    /* ----------------------------------------------------------------
     * Methods (that will be inherited by any "real" device)
     \ -------------------------------------------------------------- */

    /**
     * This method clears the list of monitored fields,
     * but only the custom ones ...
     */
    open fun clearFields() {
        logger.d("Device.clearFields: start")
        synchronized(fields) {
            activityFieldsScheduled.clear()
            activityFieldsAsFastAsPossible.clear()
            fields.clear()
            fields.addAll(applicationFields)
        }
        onFieldsCleared?.invoke()
    }

    /**
     * A CAN message will trigger updates for all connected fields, meaning
     * any field with the same ID and the same responseID will be updated.
     * For this reason we don't need to query these fields multiple times
     * in one turn.
     *
     * @param _field the field to be tested
     * @return boolean  true if field's frame is already monitored
     */
    private fun containsField(_field: Field): Boolean {
        for (i in fields.indices) {
            val field = fields.get(i)
            if (field.id == _field.id && field.responseId == _field.responseId) return true
        }
        return false
    }

    private fun containsApplicationField(_field: Field): Boolean {
        for (i in applicationFields.indices) {
            val field = applicationFields.get(i)
            if (field.id == _field.id && field.responseId == _field.responseId) return true
        }
        return false
    }

    private fun containsActivityFieldScheduled(_field: Field): Boolean {
        for (i in activityFieldsScheduled.indices) {
            val field = activityFieldsScheduled.get(i)
            if (field.id == _field.id && field.responseId == _field.responseId) return true
        }
        return false
    }

    private fun containsActivityFieldAsFastAsPossible(_field: Field): Boolean {
        for (i in activityFieldsAsFastAsPossible.indices) {
            val field = activityFieldsAsFastAsPossible.get(i)
            if (field.id == _field.id && field.responseId == _field.responseId) return true
        }
        return false
    }

    /**
     * Method to add a field to the list of monitored field.
     * The field is also immediately registered onto the device.
     *
     * @param field the field to be added
     */
    private fun addActivityField(field: Field) {
        // ass already present listeners are no being re-registered, do this always
        // register it to be saved to the database
        CanzeDataSource.instance?.let { field.addListener(it) }

        if (!field.isVirtual) {
            synchronized(fields) {
                if (!containsField(field)) {
                    // add it to the lists
                    fields.add(field)
                    activityFieldsAsFastAsPossible.add(field)
                    // if the scheduled list constains the same frame id,
                    // it can be removed there
                    if (containsActivityFieldScheduled(field)) activityFieldsScheduled.remove(field)
                }
                if (!containsActivityFieldAsFastAsPossible(field)) {
                    activityFieldsAsFastAsPossible.add(field)
                    // if the scheduled list constains the same frame id,
                    // it can be removed there
                    if (containsActivityFieldScheduled(field)) activityFieldsScheduled.remove(field)
                }
            }
        } else {
            val virtualField = field as VirtualField
            for (realField in virtualField.fields) {
                addActivityField(realField)
            }
        }
    }

    /*
    JM: I made addActivity without interval private, as to change the behavior with interval 0, which
    is used throughout the code to mean "we don't care, as fast as possible"
     */
    open fun addActivityField(field: Field, interval: Int) {
        /*
        JM changed behavior
        interval > 0 is interval
        interval == INTERVAL_ASAP (0) is frame repeat interval (as given in the frame assets, especially relevant for freeframes)
        interval == INTERVAL_ASAPFAST (-1) is ASAP (note: old behavior is ASAP for ANYTHING negative, but I am pretty sure only -1
                was ever used). This should be used sparingly, if at all. The only reason I can think of is for a fast ISO-TP field
                which has no known interval rate
        interval == INTERVAL_ONCE) (-2) is add, but remove after one successful execution (in the poller thread). This is very
                useful for i.e. tester present messages
         */

        var interval = interval
        if (field.isSelfPropelled) { // if self propelled, do not add to queue
            return
        } else if (interval > INTERVAL_ASAP) { // interval is a ms value. Continue
            // Nothing
        } else if (interval == INTERVAL_ASAP) { // if INTERVAL_ASAP, get from the frame definition
            interval = field.frame.interval
        } else if (interval == INTERVAL_ASAPFAST) { // if INTERVAL_ASAP, add to the ASAP queue
            addActivityField(field)
            return
        } else if (interval == INTERVAL_ONCE) { // if INTERVAL_ONCE. Continue
            // Nothing. The INTERVAL_ONCE will be picked up by the poller
        } else { // abort
            return
        }

        // ass already present listeners are no being re-registered, do this always
        // register it to be saved to the database
        CanzeDataSource.instance?.let { field.addListener(it) }

        if (!field.isVirtual) {
            synchronized(fields) {
                if (!containsField(field)) {
                    // add it to the lists
                    fields.add(field)
                    activityFieldsScheduled.add(field)
                    // set the fields query interval
                    field.setInterval(interval)
                }
                if (!containsActivityFieldScheduled(field)) {
                    // only add it this field id is not yet on the list of the
                    // request as fast as possible list.
                    if (!containsActivityFieldAsFastAsPossible(field)) activityFieldsScheduled.add(field)
                    // the fields interval will be ignored as the one from the
                    // applicationFields has priority
                } else {
                    // the smallest interval is the one to take
                    if (interval < field.getInterval()) field.setInterval(interval)
                }
            }
        } else {
            val virtualField = field as VirtualField
            for (realField in virtualField.fields) {
                // increase interval
                addActivityField(realField, interval * virtualField.fields.size)
            }
        }
    }

    open fun removeActivityField(field: Field) {
        synchronized(fields) {
            // only remove from the custom fields
            if (activityFieldsScheduled.remove(field)) {
                // field.setInterval(Integer.MAX_VALUE);
                // return; /*
                // remove it from the database if it is not on the other list
                if (!containsApplicationField(field) && !containsActivityFieldAsFastAsPossible(field)) {
                    fields.remove(field)
                    field.setInterval(Int.MAX_VALUE)
                    // un-register it ...
                    field.removeListener(CanzeDataSource.instance)
                }
            }
        }
    }

    open fun addApplicationField(field: Field, interval: Int) {
        // as already present listeners are not being re-registered, do this always
        // register it to be saved to the database
        CanzeDataSource.instance?.let { field.addListener(it) }

        if (!field.isVirtual) {
            synchronized(fields) {
                if (!containsField(field)) {
                    // set the fields query interval
                    field.setInterval(interval)
                    // add it to the two lists
                    fields.add(field)
                    applicationFields.add(field)
                }
            }
        } else {
            val virtualField = field as VirtualField
            for (realField in virtualField.fields) {
                // increase interval
                addApplicationField(realField, interval * virtualField.fields.size)
            }
        }
    }

    open fun removeApplicationField(field: Field) {
        synchronized(fields) {
            // only remove from the custom fields
            if (applicationFields.remove(field)) {
                // remove it from the database if it is not on the other list
                if (!containsActivityFieldScheduled(field) && !containsActivityFieldAsFastAsPossible(field)) {
                    fields.remove(field)
                    field.setInterval(Int.MAX_VALUE)
                    // un-register it ...
                    field.removeListener(CanzeDataSource.instance)
                }
            }
        }

        // remove depenand fields
        // ATTENTION; remove the field, despite if it is used by some other VF or not!
        // if(field.isVirtual())
        // {
        // may break something, so please do it manually if really needed!
        // }
    }

    /* ----------------------------------------------------------------
     * Methods (that will be inherited by any "real" device)
     \ -------------------------------------------------------------- */
    fun init(reset: Boolean) {
        // init the connection
        initConnection()

        if (reset) {
            // clean all filters (just to make sure)
            clearFields()
            logger.i("Device.init: done, reset")
        } else {
            logger.i("Device.init: done, noreset")
        }
    }

    /**
     * Stop the poller thread and wait for it to be finished. The connection stays: screens and
     * [injectRequest] use the dongle right after this. To disconnect, call [disconnect] as well.
     */
    open fun stopAndJoin() {
        logger.i("Device.stopAndJoin: start")
        this.isPollerActive = false
        val poller = pollerThread
        if (poller?.isAlive == true && poller !== Thread.currentThread()) {
            logger.i("Device.stopAndJoin: poller informed. Joining thread")
            try {
                // bounded: a poller blocked in a read of a dead socket may never return
                poller.join(STOP_TIMEOUT_MS)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
            }
            if (poller.isAlive) logger.w("Device.stopAndJoin: poller still blocked, left behind (it quits after its read)")
        } else {
            logger.i("Device.stopAndJoin: no running poller")
        }
        // the left-behind poller is no longer the current one: it stops after its read
        synchronized(pollerLock) {
            if (pollerThread === poller) pollerThread = null
        }
        logger.i("Device.stopAndJoin: poller stopped")
    }

    /**
     * Request a field from the device depending on the
     * type of field.
     *
     * @param frame the field to be requested
     * @return Message  containing the response or an error
     */
    fun requestFrame(frame: Frame?): Message? {
        if (frame == null) return null
        return requestNonNullFrame(frame)
    }

    private fun requestNonNullFrame(frame: Frame): Message {
        val msg: Message

        if (frame.isIsoTp) {
            msg = requestIsoTpFrame(frame)
        } else {
            // logger.d("********* free frame in alt mode ********: " + frame.getRID());
            if (CanZeApplication.container.appState.altFieldsMode) {
                messages.show(UserMessage.Text("Free frame in ISOTP mode:" + frame.rID, MessageLevel.ALWAYS))
            }

            msg = requestFreeFrame(frame)
        }

        if (msg.isError) {
            logger.w("Device.requestframe: " + frame.rID + " returned error " + msg.getError())
            // when the answer is empty, the timeout is to low --> increase it!
            if (intervalMultiplicator < maxIntervalMultiplicator) {
                intervalMultiplicator += 0.1
                logger.d("Device.requestframe: intervalMultiplicator+ = " + intervalMultiplicator)
            }
        } else {
            logger.d("Device.requestframe: request for " + frame.rID + " returned data " + msg.getData())
            // theory: when the answer is good, we might recover slowly --> decrease it!
            // jm: but never below 1 ----> 2015-12-14 changed 10 1.3
            if (intervalMultiplicator > minIntervalMultiplicator) {
                intervalMultiplicator -= 0.01
                logger.d("Device.requestframe: intervalMultiplicator- = " + intervalMultiplicator)
            }
        }

        return msg
    }

    /**
     * Request a free-frame type field from the device
     *
     * @param frame The frame requested
     * @return Message
     */
    abstract fun requestFreeFrame(frame: Frame): Message

    /**
     * Request an ISO-TP frame type from the device
     *
     * @param frame The frame requested
     * @return Message
     */
    abstract fun requestIsoTpFrame(frame: Frame): Message

    abstract fun initDevice(toughness: Int): Boolean

    internal abstract fun initDevice(toughness: Int, retries: Int): Boolean

    companion object {
        /** How long [stopAndJoin] waits for the poller (a dongle answer takes far less). */
        const val STOP_TIMEOUT_MS = 3000L

        const val INTERVAL_ASAP: Int = 0 // follows frame rate
        val INTERVAL_ASAPFAST: Int = -1 // truly as fast as possible

        @JvmField
        val INTERVAL_ONCE: Int = -2 // one shot

        const val TOUGHNESS_HARD: Int = 0 // hardest reset possible (ie atz)
        const val TOUGHNESS_MEDIUM: Int = 1 // medium reset (i.e. atws)
        protected const val TOUGHNESS_SOFT: Int = 2 // softest reset (i.e atd for ELM)
        protected const val TOUGHNESS_NONE: Int = 100 // just clear error status
    }
}
