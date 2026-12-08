package lu.fisch.canze.classes

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.AppContainer
import lu.fisch.canze.domain.messages.MessageLevel

class AppToastTest :
    ShouldSpec({
        should("let a message through when its level is at most the toast level") {
            AppToast.shows(MessageLevel.ALWAYS, MessageLevel.ALWAYS) shouldBe true
            AppToast.shows(MessageLevel.DONGLE, MessageLevel.DONGLE_AND_CAR) shouldBe true
            AppToast.shows(MessageLevel.DONGLE, MessageLevel.DONGLE) shouldBe true
        }

        should("drop a message whose level is above the toast level") {
            AppToast.shows(MessageLevel.DONGLE_AND_CAR, MessageLevel.ALWAYS) shouldBe false
            AppToast.shows(MessageLevel.DONGLE, MessageLevel.ALWAYS) shouldBe false
        }

        should("show nothing and not fail without a bound activity") {
            val container = AppContainer({ error("no settings in this test") })
            container.appState.toastLevel = MessageLevel.DONGLE_AND_CAR

            container.activityBound shouldBe false
            AppToast.show(container, MessageLevel.ALWAYS, "text")
            AppToast.show(container, MessageLevel.DONGLE, "text")
        }
    })
