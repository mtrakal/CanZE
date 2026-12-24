// Hosts below car API level 7 have no Header: the title and the header action go to the template builder.
// Every deprecated car template call lives in this file, nowhere else.
@file:Suppress("DEPRECATION")

package lu.fisch.canze.androidauto

import androidx.car.app.model.Action
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.PaneTemplate

/** The title and the app icon for hosts below car API level 7. */
internal fun PaneTemplate.Builder.legacyHeader(title: String): PaneTemplate.Builder = setTitle(title).setHeaderAction(Action.APP_ICON)

/** The title and the app icon for hosts below car API level 7. */
internal fun ListTemplate.Builder.legacyHeader(title: String): ListTemplate.Builder = setTitle(title).setHeaderAction(Action.APP_ICON)
