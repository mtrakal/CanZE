package lu.fisch.canze.ui.navigation

import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.domain.settings.SettingKeys

/**
 * The screens chosen for the custom tab, in tab order. Loaded from the settings (`buttonC0…13`) and
 * edited in memory until the custom buttons screen saves them; the custom tab reads it from here.
 *
 * A stored button is its screen's position in [byTitle] (the titles sorted), not the [ScreenCatalog] id.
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
        if (!CanZeApplication.container.mainActivityBound) return

        val settings = CanZeApplication.container.settingsRepository
        for (i in 0..<ScreenCatalog.CUSTOM_BUTTONS) {
            val position = settings[SettingKeys.customButton(i)] ?: -1
            if (position != -1) {
                selected.add(byTitle[position])
            }
        }
    }

    /** The titles of all screens, in [byTitle] order. */
    fun titles(): List<String> = byTitle.map { it.label() }

    /** The titles of the chosen screens, in tab order. */
    fun selectedTitles(): List<String> = selected.map { it.label() }

    /** The chosen screens, in tab order. */
    fun selectedScreens(): List<CatalogScreen> = selected.toList()

    /** The position of [entry] in [byTitle], which is what the settings store. */
    fun positionOf(entry: CatalogScreen): Int = byTitle.indexOf(entry)

    /** Appends the screen at [position] of [byTitle]. */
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
