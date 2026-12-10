package lu.fisch.canze.ui.main

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import lu.fisch.canze.R
import lu.fisch.canze.domain.home.HomeTab
import lu.fisch.canze.ui.home.HomeIcons

/**
 * State of the main menu that survives a recreation of the activity (dark mode change, rotation):
 * the shown tab and its icon, the spinner, a rebuild trigger, and the flags that
 * make the start-up work (onboarding, startup screen) run once.
 */
class MainViewModel : ViewModel() {
    var tab by mutableStateOf(HomeTab.MAIN)
        private set
    var icon by mutableIntStateOf(R.mipmap.ic_launcher)
        private set

    /** The loading spinner while the settings open. */
    var busy by mutableStateOf(false)

    /** Incremented when the custom buttons and the car may have changed: the tabs are rebuilt. */
    var refresh by mutableIntStateOf(0)
        private set

    /** The demo mode is on (the menu shows "Stop demo"). */
    var demoActive by mutableStateOf(false)

    /** The first start shows the onboarding (terms, car, permissions, connection) instead of the menu. */
    var onboarding by mutableStateOf(false)

    /** [onboarding] was decided for this process. */
    var onboardingChecked = false
    var startupHandled = false

    fun showTab(tab: HomeTab) {
        this.tab = tab
        icon = HomeIcons.forTab(tab, icon)
    }

    fun rebuildMenu() {
        refresh++
    }
}
