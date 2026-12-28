package lu.fisch.canze.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager as SystemBluetoothManager
import android.bluetooth.BluetoothSocket
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import lu.fisch.canze.domain.logging.RecordingLogger
import lu.fisch.canze.domain.settings.BluetoothState

class AndroidBluetoothManagerTest :
    ShouldSpec({
        should("be harmless on a phone without Bluetooth") {
            val bluetooth = AndroidBluetoothManager(null, TestScope(), RecordingLogger())

            bluetooth.state shouldBe BluetoothState.MISSING
            bluetooth.isConnected shouldBe false
            bluetooth.available() shouldBe 0
            bluetooth.read() shouldBe -1
            bluetooth.write("ATZ\r")
        }

        should("need a first connect before a reconnect") {
            shouldThrow<IllegalStateException> { AndroidBluetoothManager(null, TestScope(), RecordingLogger()).reconnect() }
        }

        should("try again until disconnected") {
            val scope = TestScope()
            val logger = RecordingLogger()
            val bluetooth = AndroidBluetoothManager(null, scope, logger)
            fun tries() = logger.lines.filter { "Connect failed" in it }

            bluetooth.connect("AA:BB:CC:DD:EE:FF", secure = true)
            scope.advanceTimeBy(4_500)
            tries() shouldHaveSize 3

            bluetooth.disconnect()
            scope.advanceTimeBy(10_000)
            tries() shouldHaveSize 3
        }

        should("not try again without a device address (the first start, no dongle chosen yet)") {
            val scope = TestScope()
            val logger = RecordingLogger()
            val bluetooth = AndroidBluetoothManager(null, scope, logger)

            bluetooth.connect(null, secure = true)
            scope.advanceTimeBy(10_000)

            logger.lines.filter { "Connect failed" in it } shouldHaveSize 1
            logger.lines.filter { "Starting new try" in it } shouldHaveSize 0
        }

        should("connect at once while a retry only waits, also to another dongle") {
            val scope = TestScope()
            val logger = RecordingLogger()
            val bluetooth = AndroidBluetoothManager(null, scope, logger)

            bluetooth.connect("AA:BB:CC:DD:EE:FF", secure = true)
            scope.advanceTimeBy(500)
            bluetooth.connect("11:22:33:44:55:66", secure = true)

            logger.lines.filter { "aborting connect" in it } shouldHaveSize 0
            logger.lines.filter { "Connect failed" in it } shouldHaveSize 2
            // one retry is left, the one of the last connect
            scope.advanceTimeBy(2_500)
            logger.lines.filter { "Connect failed" in it } shouldHaveSize 3
            bluetooth.disconnect()
        }

        should("close a socket that does not connect in time, and go on with the next socket type") {
            val scope = TestScope()
            val logger = RecordingLogger()
            val started = Semaphore(0)
            fun hangingSocket(): BluetoothSocket {
                val closed = CountDownLatch(1)
                return mockk {
                    every { connect() } answers {
                        started.release()
                        closed.await(5, TimeUnit.SECONDS)
                        throw IOException("socket closed")
                    }
                    every { close() } answers { closed.countDown() }
                    every { isConnected } returns false
                }
            }
            val device = mockk<BluetoothDevice> {
                every { createRfcommSocketToServiceRecord(any()) } answers { hangingSocket() }
                every { createInsecureRfcommSocketToServiceRecord(any()) } answers { hangingSocket() }
            }
            val adapter = mockk<BluetoothAdapter> {
                every { isEnabled } returns true
                every { getRemoteDevice(any<String>()) } returns device
                every { cancelDiscovery() } returns true
            }
            val system = mockk<SystemBluetoothManager> { every { this@mockk.adapter } returns adapter }
            val bluetooth = AndroidBluetoothManager(system, scope, logger, connectTimeoutMs = 1_000)

            val connecting = thread { bluetooth.connect("AA:BB:CC:DD:EE:FF", secure = true) }
            // secure, then insecure SPP: each one hangs until the timeout closes it
            repeat(2) {
                started.tryAcquire(5, TimeUnit.SECONDS) shouldBe true
                scope.advanceTimeBy(1_001)
            }
            connecting.join(5_000)

            connecting.isAlive shouldBe false
            logger.lines.filter { "takes longer than 1000 ms" in it } shouldHaveSize 2
            bluetooth.disconnect()
        }
    })
