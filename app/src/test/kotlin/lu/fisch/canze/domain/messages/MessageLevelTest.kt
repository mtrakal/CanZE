package lu.fisch.canze.domain.messages

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

class MessageLevelTest :
    ShouldSpec({
        should("store explicit values, as the toast level setting always did") {
            MessageLevel.entries.associateWith { it.value } shouldBe mapOf(
                MessageLevel.ALWAYS to 0,
                MessageLevel.DONGLE to 1,
                MessageLevel.DONGLE_AND_CAR to 2,
            )
        }

        should("show a message when its level is at most the setting") {
            MessageLevel.entries.forEach { message ->
                MessageLevel.entries.forEach { setting ->
                    message.isShownAt(setting) shouldBe (message.value <= setting.value)
                }
            }
            MessageLevel.ALWAYS.isShownAt(MessageLevel.ALWAYS) shouldBe true
            MessageLevel.DONGLE.isShownAt(MessageLevel.ALWAYS) shouldBe false
            MessageLevel.DONGLE_AND_CAR.isShownAt(MessageLevel.DONGLE) shouldBe false
        }

        should("default to the dongle level") {
            MessageLevel.DEFAULT shouldBe MessageLevel.DONGLE
        }

        should("find a level by its stored value, and none for an unknown one") {
            MessageLevel.entries.forEach { MessageLevel.fromValue(it.value) shouldBe it }
            MessageLevel.fromValue(3) shouldBe null
            MessageLevel.fromValue(-1) shouldBe null
            MessageLevel.fromValue(null) shouldBe null
        }
    })
