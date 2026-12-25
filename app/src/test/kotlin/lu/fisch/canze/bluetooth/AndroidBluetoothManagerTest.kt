package lu.fisch.canze.bluetooth

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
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
    })
