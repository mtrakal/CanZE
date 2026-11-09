package lu.fisch.canze.classes

import java.util.Locale
import lu.fisch.canze.ui.navigation.Screen

class Activity(val id: Int, titleId: Int, @JvmField val drawable: Int, @JvmField val screen: Screen) {
    @JvmField
    val title: String

    init {
        this.title = AppStrings.getStringSingle(titleId).uppercase(Locale.getDefault())
    }

    override fun toString(): String = title
}
