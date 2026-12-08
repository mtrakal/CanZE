package lu.fisch.canze

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import lu.fisch.canze.data.settings.inMemorySettings
import lu.fisch.canze.ui.ComposeMainActivity

class ActivityBindingTest :
    ShouldSpec({
        should("do nothing and report no storage while no activity is bound") {
            val container = AppContainer({ inMemorySettings() })

            container.activityBound shouldBe false
            container.debugConsole.shouldBeNull()
            container.applicationFields.shouldBeNull()
            container.settingsReloader.shouldBeNull()
            container.externalStorage.shouldBeNull()
            container.activeTheme.shouldBeNull()
            container.darkModeHandler.shouldBeNull()
            container.bluetoothIconHandler.shouldBeNull()
            container.isExternalStorageWritable() shouldBe false
            // the call sites use `?.`: without an activity they are no-ops
            container.debugConsole?.dropDebugMessage("text")
            container.settingsReloader?.reloadSettings()
        }

        should("route the calls to the bound activity") {
            val container = AppContainer({ inMemorySettings() })
            val main = mockk<ComposeMainActivity>(relaxed = true)
            every { main.isExternalStorageWritable } returns true

            container.bindActivity(main)

            container.activityBound shouldBe true
            container.debugConsole.shouldNotBeNull()
            container.isExternalStorageWritable() shouldBe true
            container.debugConsole?.appendDebugMessage("ok")
            container.settingsReloader?.reloadSettings()
            container.applicationFields?.registerApplicationFields()
            verify { main.appendDebugMessage("ok") }
            verify { main.reloadSettings() }
            verify { main.registerApplicationFields() }
        }

        should("forget the activity when it is unbound") {
            val container = AppContainer({ inMemorySettings() })
            val main = mockk<ComposeMainActivity>(relaxed = true)
            every { main.isExternalStorageWritable } returns true
            container.bindActivity(main)

            container.unbindActivity(main)

            container.activityBound shouldBe false
            container.debugConsole.shouldBeNull()
            container.isExternalStorageWritable() shouldBe false
        }

        should("ignore an unbind from an activity that is no longer bound") {
            val container = AppContainer({ inMemorySettings() })
            val old = mockk<ComposeMainActivity>(relaxed = true)
            val current = mockk<ComposeMainActivity>(relaxed = true)
            container.bindActivity(old)
            container.bindActivity(current)

            container.unbindActivity(old)

            container.activityBound shouldBe true
            container.debugConsole shouldBe current
        }
    })
