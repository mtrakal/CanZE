package lu.fisch.canze.interfaces

import android.content.res.Resources.Theme

/** The theme of the topmost screen, used by the widgets to resolve theme colours; null if unknown. */
interface ActiveTheme {
    var localTheme: Theme?
}
