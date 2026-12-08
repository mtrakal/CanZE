package lu.fisch.canze.ui.navigation

import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.domain.settings.SettingKeys

/**
 * The screens chosen for the custom tab, in tab order. Loaded from the settings (`buttonC0…13`) and
 * edited in memory until the custom buttons screen saves them; the custom tab reads it from here.
 *
 * The settings keep the screens as their [CatalogScreen.key]s, comma separated, in tab order
 * (`SettingKeys.customScreens`); unknown keys are ignored.
 */
object CustomTabSelection {
    private val selected = ArrayList<CatalogScreen>()

    /** Every screen, sorted by its upper-case title. */
    val byTitle: List<CatalogScreen> by lazy { ScreenCatalog.all.sortedWith(compareBy { it.label() }) }

    init {
        loadSelection()
    }

    fun loadSelection() {
        selected.clear()
        // avoid crash on context problem
        if (!CanZeApplication.container.activityBound) return

        selected.addAll(decode(CanZeApplication.container.settingsRepository[SettingKeys.customScreens]))
    }

    /** The places on the custom tab. */
    const val MAX_BUTTONS: Int = 14

    /** The screens of the stored [text] (keys separated by commas), in order; unknown keys are skipped, at most [MAX_BUTTONS]. */
    fun decode(text: String?): List<CatalogScreen> =
        text.orEmpty().split(SEPARATOR).mapNotNull { ScreenCatalog.find(it.trim()) }.take(MAX_BUTTONS)

    /** The text to store for [screens]: their keys, separated by commas. */
    fun encode(screens: List<CatalogScreen>): String = screens.take(MAX_BUTTONS).joinToString(SEPARATOR) { it.key }

    private const val SEPARATOR = ","

    /** The titles of all screens, in [byTitle] order. */
    fun titles(): List<String> = byTitle.map { it.label() }

    /** The titles of the chosen screens, in tab order. */
    fun selectedTitles(): List<String> = selected.map { it.label() }

    /** The chosen screens, in tab order. */
    fun selectedScreens(): List<CatalogScreen> = selected.toList()

    /** The keys of the chosen screens, in tab order. */
    fun selectedKeys(): List<String> = selected.map { it.key }

    /** Appends the screen at [position] of [byTitle] (the picker list, not stored). */
    fun add(position: Int) {
        if (position >= 0 && position < byTitle.size) selected.add(byTitle[position])
    }

    fun remove(index: Int) {
        if (index >= 0 && index < selected.size) selected.removeAt(index)
    }

    fun moveUp(index: Int): Boolean {
        if (index > 0 && index < selected.size) {
            val entry = selected.removeAt(index)
            selected.add(index - 1, entry)
            return true
        }
        return false
    }

    fun moveDown(index: Int): Boolean {
        if (index >= 0 && index < selected.size - 1) {
            val entry = selected.removeAt(index)
            selected.add(index + 1, entry)
            return true
        }
        return false
    }
}
