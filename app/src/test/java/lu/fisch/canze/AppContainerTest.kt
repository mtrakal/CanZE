package lu.fisch.canze

import android.content.SharedPreferences
import java.lang.reflect.Proxy
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.devices.Http
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class AppContainerTest {

    @Test
    fun settingsAreReadOnFirstUseAndOnlyOnce() {
        var reads = 0
        val prefs = fakePreferences()
        val container = AppContainer({
            reads++
            prefs
        })

        assertEquals(0, reads)
        assertSame(prefs, container.settings)
        assertSame(prefs, container.settings)
        assertEquals(1, reads)
    }

    @Test
    fun fieldsAndEcusAreTheSingletons() {
        val container = AppContainer({ fakePreferences() })

        assertSame(Fields.instance, container.fields)
        assertSame(Ecus.instance, container.ecus)
    }

    @Test
    fun mainActivityDeviceAndFieldsGoThroughTheContainer() {
        val container = CanZeApplication.container
        val previous = container.device
        try {
            val device = Http()
            MainActivity.device = device
            assertSame(device, container.device)

            container.device = null
            assertNull(MainActivity.device)
            assertSame(container.fields, MainActivity.fields)
        } finally {
            container.device = previous
        }
    }

    private fun fakePreferences(): SharedPreferences =
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(SharedPreferences::class.java)) { _, _, _ -> null }
            as SharedPreferences
}
