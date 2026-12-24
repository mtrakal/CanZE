package lu.fisch.canze.devices

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import lu.fisch.canze.actors.Frame
import lu.fisch.canze.actors.Message
import lu.fisch.canze.domain.connection.ConnectionRestart
import lu.fisch.canze.domain.logging.RecordingLogger

/** The poller thread: stopping it never hangs, a restart never leaves a second poller running. */
class DevicePollerTest :
    ShouldSpec({
        should("stop a poller blocked in a read of a dead socket within the timeout") {
            val device = BlockingDevice()
            device.initConnection()
            device.initStarted.await(2, TimeUnit.SECONDS) shouldBe true
            val blocked = device.pollerThread

            val start = System.currentTimeMillis()
            device.stopAndJoin()

            (System.currentTimeMillis() - start) shouldBeLessThan Device.STOP_TIMEOUT_MS + 1000
            device.pollerThread shouldBe null
            blocked?.isAlive shouldBe true
            // the read returns at last: the left-behind poller quits
            device.release.countDown()
            blocked?.join(2000)
            blocked?.isAlive shouldBe false
        }

        should("keep the poller the restart started after a failed init") {
            lateinit var device: BlockingDevice
            device = BlockingDevice(failFirstInit = true, restart = { device.initConnection() })
            device.initConnection()
            device.initStarted.await(2, TimeUnit.SECONDS) shouldBe true

            // the second poller (started by the restart) is the current one, no third one appears
            val second = device.pollerThread
            second shouldNotBe null
            second?.isAlive shouldBe true
            device.initConnection()
            device.pollerThread shouldBe second
            device.inits.get() shouldBe 2

            device.release.countDown()
            device.stopAndJoin()
        }
    })

/** A connected dongle whose (successful) init blocks until [release], as a read of a dead socket. */
private class BlockingDevice(private val failFirstInit: Boolean = false, restart: () -> Unit = {}) :
    Device(logger = RecordingLogger(), connectionRestart = ConnectionRestart { restart() }) {
    val inits = AtomicInteger()
    val initStarted = CountDownLatch(1)
    val release = CountDownLatch(1)

    override val isConnected: Boolean
        get() = true

    override fun initDevice(toughness: Int): Boolean {
        if (inits.incrementAndGet() == 1 && failFirstInit) return false
        initStarted.countDown()
        release.await()
        return true
    }

    override fun initDevice(toughness: Int, retries: Int) = initDevice(toughness)

    override fun requestFreeFrame(frame: Frame): Message = throw UnsupportedOperationException()

    override fun requestIsoTpFrame(frame: Frame): Message = throw UnsupportedOperationException()
}
