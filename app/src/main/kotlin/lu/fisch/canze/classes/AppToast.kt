package lu.fisch.canze.classes

import android.content.Context
import android.widget.Toast
import java.util.Locale
import lu.fisch.canze.AppContainer
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.domain.messages.MessageLevel
import me.drakeet.support.toast.ToastCompat

/**
 * Toasts for code without an Activity. A toast is shown only while a ComposeMainActivity is bound to the
 * [AppContainer] and not finishing, and only when its level passes the `toastLevel` setting.
 */
object AppToast {
    // message is non-null on purpose: with String? Kotlin would resolve toast(level, text) to the
    // vararg format overload below, which then calls itself (StackOverflowError)
    fun toast(level: MessageLevel, message: String) {
        show(CanZeApplication.container, level, message)
    }

    fun toast(level: MessageLevel, format: String, vararg arguments: Any?) {
        val finalMessage = String.format(Locale.getDefault(), format, *arguments)
        toast(level, finalMessage)
    }

    fun toast(level: MessageLevel, resource: Int) {
        toast(level, AppStrings.getStringSingle(resource))
    }

    /** The level test of [toast]: the lower the toast level is set, the fewer messages come through. */
    internal fun shows(level: MessageLevel, toastLevel: MessageLevel): Boolean = level.isShownAt(toastLevel)

    internal fun show(container: AppContainer, level: MessageLevel, message: String) {
        if (!shows(level, container.appState.toastLevel)) return
        container.postToUi {
            // the application context comes from the container, so no null pointer can happen here
            val c: Context? = container.appContext
            if (c != null) {
                ToastCompat.makeText(c, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
