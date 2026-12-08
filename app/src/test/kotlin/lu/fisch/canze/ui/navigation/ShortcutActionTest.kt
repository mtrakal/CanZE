package lu.fisch.canze.ui.navigation

import android.view.KeyEvent
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

class ShortcutActionTest :
    ShouldSpec({
        fun press(keyCode: Int, ctrl: Boolean = false, alt: Boolean = false, shift: Boolean = false, modern: Boolean = true) =
            shortcutAction(keyCode, ctrl, alt, shift, modern)

        should("open the bar items with Ctrl+1 to Ctrl+5 in their order") {
            press(KeyEvent.KEYCODE_1, ctrl = true) shouldBe ShortcutAction.Open(TopLevel.HOME)
            press(KeyEvent.KEYCODE_3, ctrl = true) shouldBe ShortcutAction.Open(TopLevel.BATTERY)
            press(KeyEvent.KEYCODE_5, ctrl = true) shouldBe ShortcutAction.Open(TopLevel.RANGE)
        }

        should("ignore digits beyond the bar, without Ctrl, with other modifiers and in the classic style") {
            press(KeyEvent.KEYCODE_6, ctrl = true) shouldBe null
            press(KeyEvent.KEYCODE_0, ctrl = true) shouldBe null
            press(KeyEvent.KEYCODE_1) shouldBe null
            press(KeyEvent.KEYCODE_1, ctrl = true, shift = true) shouldBe null
            press(KeyEvent.KEYCODE_1, ctrl = true, alt = true) shouldBe null
            press(KeyEvent.KEYCODE_1, ctrl = true, modern = false) shouldBe null
        }

        should("go back with Alt+Left in both styles, not with a plain or Ctrl arrow") {
            press(KeyEvent.KEYCODE_DPAD_LEFT, alt = true) shouldBe ShortcutAction.Back
            press(KeyEvent.KEYCODE_DPAD_LEFT, alt = true, modern = false) shouldBe ShortcutAction.Back
            press(KeyEvent.KEYCODE_DPAD_LEFT) shouldBe null
            press(KeyEvent.KEYCODE_DPAD_LEFT, ctrl = true, alt = true) shouldBe null
        }
    })
