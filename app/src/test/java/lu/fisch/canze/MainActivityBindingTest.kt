package lu.fisch.canze

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.data.settings.inMemorySettings

class MainActivityBindingTest :
    ShouldSpec({
        should("do nothing and report no storage while no MainActivity is bound") {
            val container = AppContainer({ inMemorySettings() })

            container.mainActivityBound shouldBe false
            container.debugConsole.shouldBeNull()
            container.applicationFields.shouldBeNull()
            container.settingsReloader.shouldBeNull()
            container.externalStorage.shouldBeNull()
            container.activeTheme.shouldBeNull()
            container.darkModeHandler.shouldBeNull()
            container.bluetoothIconHandler.shouldBeNull()
            container.isExternalStorageWritable() shouldBe false
            // the call sites use `?.`: without a MainActivity they are no-ops
            container.debugConsole?.dropDebugMessage("text")
            container.settingsReloader?.reloadSettings()
        }

        should("route the calls to the bound MainActivity") {
            val container = AppContainer({ inMemorySettings() })
            val main = mockk<MainActivity>(relaxed = true)
            every { main.isExternalStorageWritable } returns true

            container.bindMainActivity(main)

            container.mainActivityBound shouldBe true
            container.debugConsole.shouldNotBeNull()
            container.isExternalStorageWritable() shouldBe true
            container.debugConsole?.appendDebugMessage("ok")
            container.settingsReloader?.reloadSettings()
            container.applicationFields?.registerApplicationFields()
            verify { main.appendDebugMessage("ok") }
            verify { main.reloadSettings() }
            verify { main.registerApplicationFields() }
        }

        should("forget the MainActivity when it is unbound") {
            val container = AppContainer({ inMemorySettings() })
            val main = mockk<MainActivity>(relaxed = true)
            every { main.isExternalStorageWritable } returns true
            container.bindMainActivity(main)

            container.unbindMainActivity(main)

            container.mainActivityBound shouldBe false
            container.debugConsole.shouldBeNull()
            container.isExternalStorageWritable() shouldBe false
        }

        should("ignore an unbind from a MainActivity that is no longer bound") {
            val container = AppContainer({ inMemorySettings() })
            val old = mockk<MainActivity>(relaxed = true)
            val current = mockk<MainActivity>(relaxed = true)
            container.bindMainActivity(old)
            container.bindMainActivity(current)

            container.unbindMainActivity(old)

            container.mainActivityBound shouldBe true
            container.debugConsole shouldBe current
        }
    })
