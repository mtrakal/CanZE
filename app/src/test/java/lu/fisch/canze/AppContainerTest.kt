package lu.fisch.canze

import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.actors.Ecus
import lu.fisch.canze.actors.Fields
import lu.fisch.canze.data.settings.inMemorySettings
import lu.fisch.canze.devices.Http
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class AppContainerTest {

    @Test
    fun settingsAreReadOnFirstUseAndOnlyOnce() {
        var reads = 0
        val settings = inMemorySettings()
        val container = AppContainer({
            reads++
            settings
        })

        assertEquals(0, reads)
        assertSame(settings, container.settingsRepository)
        assertSame(settings, container.settingsRepository)
        assertEquals(1, reads)
    }

    @Test
    fun fieldsAndEcusAreTheSingletons() {
        val container = AppContainer({ inMemorySettings() })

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
}
