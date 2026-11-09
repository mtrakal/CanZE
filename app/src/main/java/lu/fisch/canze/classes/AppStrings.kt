package lu.fisch.canze.classes

import android.content.Context
import android.content.res.Resources.NotFoundException
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.domain.logging.AppLog

/**
 * String resources for code without an Activity: they are read through the application context of
 * the [lu.fisch.canze.AppContainer]. Without a context (unit tests) the lookups return "" and null.
 */
object AppStrings {
    /** The string [resId] in the app language, or "" when there is no context or no such resource. */
    fun getStringSingle(resId: Int): String = singleFrom(CanZeApplication.container.appContext, resId)

    /** The string array [resId], or null when there is no context or no such resource. */
    fun getStringList(resId: Int): Array<String?>? = listFrom(CanZeApplication.container.appContext, resId)

    internal fun singleFrom(context: Context?, resId: Int): String {
        val res = context?.resources ?: return ""
        return try {
            res.getString(resId)
        } catch (e: NotFoundException) {
            AppLog.d("Missing string resource $resId: ${e.message}")
            ""
        }
    }

    internal fun listFrom(context: Context?, resId: Int): Array<String?>? {
        val res = context?.resources ?: return null
        return try {
            res.getStringArray(resId)
        } catch (e: NotFoundException) {
            AppLog.d("Missing string resource $resId: ${e.message}")
            null
        }
    }
}
