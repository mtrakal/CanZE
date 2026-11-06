package lu.fisch.canze.ui.settings

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** `SettingsCustomActivity` as a ViewModel; the template for MockK: the store is a mock. */
@OptIn(ExperimentalCoroutinesApi::class)
class CustomButtonsViewModelTest :
    ShouldSpec({
        beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
        afterTest { Dispatchers.resetMain() }

        fun store(selected: List<String> = listOf("BATTERY", "DRIVING")): CustomButtonsStore = mockk(relaxed = true) {
            every { allTitles } returns listOf("CONSUMPTION", "CHARGING", "BATTERY")
            every { selectedTitles() } returns selected
            every { moveUp(any()) } returns true
            every { moveDown(any()) } returns true
        }

        should("start with all and the chosen screens, nothing picked") {
            val state = CustomButtonsViewModel(store()).state.value

            state.all shouldBe listOf("CONSUMPTION", "CHARGING", "BATTERY")
            state.selected shouldBe listOf("BATTERY", "DRIVING")
            state.allPosition shouldBe -1
            state.selectedHighlight shouldBe -1
        }

        should("add only a picked screen") {
            val store = store()
            val viewModel = CustomButtonsViewModel(store)

            viewModel.onIntent(CustomButtonsIntent.Add)
            verify(exactly = 0) { store.add(any()) }

            viewModel.onIntent(CustomButtonsIntent.PickAll(2))
            viewModel.onIntent(CustomButtonsIntent.Add)
            verify { store.add(2) }
        }

        should("keep the picked position but drop the highlight after a removal, as the old list") {
            val viewModel = CustomButtonsViewModel(store())

            viewModel.onIntent(CustomButtonsIntent.PickSelected(1))
            viewModel.onIntent(CustomButtonsIntent.Remove)

            viewModel.state.value.selectedPosition shouldBe 1
            viewModel.state.value.selectedHighlight shouldBe -1
        }

        should("move the picked screen and keep it highlighted") {
            val store = store()
            val viewModel = CustomButtonsViewModel(store)

            viewModel.onIntent(CustomButtonsIntent.PickSelected(1))
            viewModel.onIntent(CustomButtonsIntent.Up)

            verify { store.moveUp(1) }
            viewModel.state.value.selectedPosition shouldBe 0
            viewModel.state.value.selectedHighlight shouldBe 0
        }

        should("not move past the end") {
            val store = store().also { every { it.moveDown(1) } returns false }
            val viewModel = CustomButtonsViewModel(store)

            viewModel.onIntent(CustomButtonsIntent.PickSelected(1))
            viewModel.onIntent(CustomButtonsIntent.Down)

            viewModel.state.value.selectedPosition shouldBe 1
        }

        should("save and close on done, only close on cancel") {
            runTest {
                val store = store()
                val viewModel = CustomButtonsViewModel(store)
                val effects = mutableListOf<CustomButtonsEffect>()
                val collecting = launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.collect { effects += it } }

                viewModel.onIntent(CustomButtonsIntent.Cancel)
                verify(exactly = 0) { store.save() }
                viewModel.onIntent(CustomButtonsIntent.Done)

                verifyOrder { store.save() }
                effects shouldBe listOf(CustomButtonsEffect.Close, CustomButtonsEffect.Close)
                collecting.cancel()
            }
        }
    })
