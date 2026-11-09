package lu.fisch.canze.ui.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import lu.fisch.canze.classes.ActivityRegistry
import lu.fisch.canze.domain.settings.SettingKeys
import lu.fisch.canze.domain.settings.SettingsRepository
import lu.fisch.canze.ui.home.HomeMenu
import lu.fisch.canze.ui.mvi.MviViewModel

/** The buttons of the custom tab: all screens and the chosen ones, edited in place (as before). */
interface CustomButtonsStore {
    /** Titles of all screens that can be put on the custom tab. */
    val allTitles: List<String>

    /** Titles of the chosen screens, in order. */
    fun selectedTitles(): List<String>

    fun add(allIndex: Int)

    fun remove(selectedIndex: Int)

    /** false when the button is already first / last. */
    fun moveUp(selectedIndex: Int): Boolean

    fun moveDown(selectedIndex: Int): Boolean

    /** Stores the choice (settings `buttonC0` … `buttonC13`). */
    fun save()
}

/** [CustomButtonsStore] over `ActivityRegistry`, whose selection the custom tab shows. */
class RegistryCustomButtonsStore(private val settings: SettingsRepository, private val registry: ActivityRegistry = ActivityRegistry.instance) :
    CustomButtonsStore {
    override val allTitles: List<String> get() = registry.getActivities().map { it.orEmpty() }

    override fun selectedTitles(): List<String> = registry.getSelected().map { it.orEmpty() }

    override fun add(allIndex: Int) = registry.addToSelected(allIndex)

    override fun remove(selectedIndex: Int) = registry.removeFromSelected(selectedIndex)

    override fun moveUp(selectedIndex: Int) = registry.moveSelectedUp(selectedIndex)

    override fun moveDown(selectedIndex: Int) = registry.moveSelectedDown(selectedIndex)

    override fun save() {
        settings.edit {
            for (i in 0 until HomeMenu.CUSTOM_BUTTONS) {
                this[SettingKeys.customButton(i)] = if (i < registry.selectedSize()) registry.getPos(registry.selectedGet(i)) else -1
            }
        }
    }
}

data class CustomButtonsState(
    val all: List<String>,
    val selected: List<String>,
    /** The picked rows; -1 for none. */
    val allPosition: Int = -1,
    val selectedPosition: Int = -1,
    /**
     * The highlighted row of the chosen list. The old ListView lost its highlight when the list was
     * rebuilt (add, remove) but kept the picked position; up / down highlighted it again.
     */
    val selectedHighlight: Int = -1,
)

sealed interface CustomButtonsIntent {
    data class PickAll(val index: Int) : CustomButtonsIntent

    data class PickSelected(val index: Int) : CustomButtonsIntent

    data object Add : CustomButtonsIntent

    data object Remove : CustomButtonsIntent

    data object Up : CustomButtonsIntent

    data object Down : CustomButtonsIntent

    /** Back or the up arrow: save, then leave. */
    data object Done : CustomButtonsIntent

    /** "Cancel" in the menu: leave without saving. */
    data object Cancel : CustomButtonsIntent
}

sealed interface CustomButtonsEffect {
    data object Close : CustomButtonsEffect
}

/** `SettingsCustomActivity`: add, remove and reorder the custom tab's buttons. */
class CustomButtonsViewModel(private val store: CustomButtonsStore) : MviViewModel<CustomButtonsState, CustomButtonsIntent, CustomButtonsEffect>() {

    private val mutableState = MutableStateFlow(CustomButtonsState(store.allTitles, store.selectedTitles()))
    override val state: StateFlow<CustomButtonsState> = mutableState.asStateFlow()

    override fun onIntent(intent: CustomButtonsIntent) {
        when (intent) {
            is CustomButtonsIntent.PickAll -> mutableState.update { it.copy(allPosition = intent.index) }

            is CustomButtonsIntent.PickSelected -> mutableState.update { it.copy(selectedPosition = intent.index, selectedHighlight = intent.index) }

            CustomButtonsIntent.Add -> add()

            CustomButtonsIntent.Remove -> remove()

            CustomButtonsIntent.Up -> move(-1, store::moveUp)

            CustomButtonsIntent.Down -> move(1, store::moveDown)

            CustomButtonsIntent.Done -> {
                store.save()
                sendEffect(CustomButtonsEffect.Close)
            }

            CustomButtonsIntent.Cancel -> sendEffect(CustomButtonsEffect.Close)
        }
    }

    private fun add() {
        val position = mutableState.value.allPosition
        if (position == NONE) return
        store.add(position)
        reload()
    }

    private fun remove() {
        val position = mutableState.value.selectedPosition
        if (position == NONE) return
        store.remove(position)
        reload()
    }

    /** Up or down by [step]; the moved row stays picked and highlighted. */
    private fun move(step: Int, moveInStore: (Int) -> Boolean) {
        val position = mutableState.value.selectedPosition
        if (position != NONE && moveInStore(position)) reload(selectedPosition = position + step)
    }

    /** The chosen list was rebuilt: the position stays, the highlight only after up / down. */
    private fun reload(selectedPosition: Int? = null) {
        mutableState.update {
            it.copy(
                selected = store.selectedTitles(),
                selectedPosition = selectedPosition ?: it.selectedPosition,
                selectedHighlight = selectedPosition ?: -1,
            )
        }
    }
}

/** No row picked (as the old `ListView` positions). */
private const val NONE = -1
