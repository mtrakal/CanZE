package lu.fisch.canze.domain.messages

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class UserMessageBusTest {

    @Test
    fun aCollectorGetsTheMessagesInOrder() = runBlocking {
        val bus = UserMessageBus()
        val first = UserMessage.Text("connecting")
        val second = UserMessage.Resource(42, MessageLevel.DONGLE)
        val received = async(start = CoroutineStart.UNDISPATCHED) { bus.messages.take(2).toList() }

        bus.show(first)
        bus.show(second)

        assertEquals(listOf(first, second), received.await())
    }

    @Test
    fun withoutACollector_showDropsTheMessageAndDoesNotBlock() {
        val bus = UserMessageBus()

        repeat(1000) { bus.show(UserMessage.Text("nobody listens $it")) }
    }

    @Test
    fun aBurstDoesNotBlockTheProducerAndKeepsTheNewest() = runBlocking {
        val bus = UserMessageBus()
        val received = async(start = CoroutineStart.UNDISPATCHED) { bus.messages.take(1).toList() }

        // the collector is suspended until this test yields, so everything piles up in the buffer
        repeat(100) { bus.show(UserMessage.Text("message $it")) }

        val first = received.await().single() as UserMessage.Text
        assertEquals("message 84", first.text) // 16 newest kept: 84..99
    }
}
