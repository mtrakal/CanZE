package lu.fisch.canze.devices

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.shouldBe
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Message
import lu.fisch.canze.data.coroutines.AppDispatchers
import lu.fisch.canze.domain.connection.ConnectionRestart
import lu.fisch.canze.domain.logging.RecordingLogger

/** The poller coroutine: stopping it never hangs, a restart never leaves a second poller running. */
class DevicePollerTest :
    ShouldSpec({
        // the poller does blocking dongle I/O: a real IO dispatcher, as in the app
        val scope = CoroutineScope(SupervisorJob() + AppDispatchers.io)
        afterSpec { scope.cancel() }

        should("stop a poller blocked in a read of a dead socket within the timeout") {
            val device = BlockingDevice(scope)
            device.initConnection()
            device.initStarted.await(2, TimeUnit.SECONDS) shouldBe true

            val start = System.currentTimeMillis()
            device.stopAndJoin()

            (System.currentTimeMillis() - start) shouldBeLessThan Device.STOP_TIMEOUT_MS + 1000
            device.isPollerActive shouldBe false
            // the read returns at last: the left-behind poller quits
            device.release.countDown()
            device.finished.await(2, TimeUnit.SECONDS) shouldBe true
        }

        should("close the connection on abort, so the blocked read returns at once") {
            val device = BlockingDevice(scope)
            device.initConnection()
            device.initStarted.await(2, TimeUnit.SECONDS) shouldBe true

            val start = System.currentTimeMillis()
            device.abortPoller()

            (System.currentTimeMillis() - start) shouldBeLessThan 1000
            device.disconnects.get() shouldBe 1
            device.finished.await(1, TimeUnit.SECONDS) shouldBe true
        }

        should("start one poller after a failed init and its restart") {
            lateinit var device: BlockingDevice
            // as ConnectionManager.restart: stop (join) the failed poller, then connect again
            device = BlockingDevice(scope, failFirstInit = true, restart = {
                device.stopAndJoin()
                device.initConnection()
            })
            device.initConnection()
            device.initStarted.await(2, TimeUnit.SECONDS) shouldBe true

            // the poller the restart started runs; another initConnection starts no third one
            device.isPollerActive shouldBe true
            device.initConnection()
            device.inits.get() shouldBe 2

            device.release.countDown()
            device.stopAndJoin()
            device.isPollerActive shouldBe false
        }
    })

/** A connected dongle whose (successful) init blocks until [release] or a disconnect, as a read of a dead socket. */
private class BlockingDevice(scope: CoroutineScope, private val failFirstInit: Boolean = false, restart: () -> Unit = {}) :
    Device(logger = RecordingLogger(), connectionRestart = ConnectionRestart { restart() }, pollerScope = { scope }) {
    val inits = AtomicInteger()
    val disconnects = AtomicInteger()
    val initStarted = CountDownLatch(1)
    val release = CountDownLatch(1)
    val finished = CountDownLatch(1)

    override val isConnected: Boolean
        get() = disconnects.get() == 0

    override fun disconnect() {
        disconnects.incrementAndGet()
        release.countDown()
    }

    override fun initDevice(toughness: Int): Boolean {
        if (inits.incrementAndGet() == 1 && failFirstInit) return false
        initStarted.countDown()
        release.await()
        finished.countDown()
        return true
    }

    override fun initDevice(toughness: Int, retries: Int) = initDevice(toughness)

    override fun requestFreeFrame(frame: Frame): Message = throw UnsupportedOperationException()

    override fun requestIsoTpFrame(frame: Frame): Message = throw UnsupportedOperationException()
}
