package lu.fisch.canze.widgets

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Colours that widget specs name as `@color/…` strings are looked up by name at runtime, so lint
 * reports them as unused: they must stay in colors.xml with their values. (Robolectric does not
 * parse the `@color/` prefix that Android's `getIdentifier` accepts, so the test uses bare names.)
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class RuntimeColorResourcesTest {
    @Test
    fun colorsNamedInWidgetSpecsExist() {
        val context = RuntimeEnvironment.getApplication()
        mapOf("transGreen" to "#ff30ff30", "transRed" to "#ffff3030").forEach { (name, value) ->
            val id = context.resources.getIdentifier(name, "color", context.packageName)
            assertEquals(name, value, context.resources.getString(id))
        }
    }
}
