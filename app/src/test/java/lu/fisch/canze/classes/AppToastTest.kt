package lu.fisch.canze.classes

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.AppContainer
import lu.fisch.canze.domain.settings.AppConstants

class AppToastTest :
    ShouldSpec({
        should("let a message through when its level is at most the toast level") {
            AppToast.shows(level = 0, toastLevel = 0) shouldBe true
            AppToast.shows(level = 1, toastLevel = 2) shouldBe true
        }

        should("drop a message whose level is above the toast level") {
            AppToast.shows(level = 2, toastLevel = 0) shouldBe false
            AppToast.shows(level = 1, toastLevel = 0) shouldBe false
        }

        should("show nothing and not fail without a bound MainActivity") {
            val container = AppContainer({ error("no settings in this test") })
            container.appState.toastLevel = AppConstants.TOAST_ELMCAR.toInt()

            container.mainActivityBound shouldBe false
            AppToast.show(container, AppConstants.TOAST_NONE.toInt(), "text")
            AppToast.show(container, AppConstants.TOAST_ELM.toInt(), "text")
        }
    })
