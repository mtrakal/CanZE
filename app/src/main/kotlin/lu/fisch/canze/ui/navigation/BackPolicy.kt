package lu.fisch.canze.ui.navigation

import androidx.navigation3.runtime.NavKey

/**
 * How many entries a back press removes from [backStack]. Normally one. The explicit driving HUD
 * (landscape lock) closed while the device is held in landscape would land on the driving screen,
 * which re-renders as the auto HUD there: so both are removed and back returns to where driving came from.
 */
fun entriesToPop(backStack: List<NavKey>, landscape: Boolean): Int {
    val closesHudOverDriving = landscape &&
        backStack.size > 2 &&
        backStack.last() == Screen.DrivingHud &&
        backStack[backStack.lastIndex - 1] == Screen.Driving
    return if (closesHudOverDriving) 2 else 1
}
