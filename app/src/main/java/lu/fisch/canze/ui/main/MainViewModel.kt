package lu.fisch.canze.ui.main

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.domain.home.HomeTab
import lu.fisch.canze.domain.news.News
import lu.fisch.canze.ui.home.HomeIcons

/**
 * State of the main menu that survives a recreation of the activity (dark mode change, rotation):
 * the shown tab and its icon, the spinner, the news line, a rebuild trigger, and the flags that
 * make the start-up work (disclaimer, startup screen) run once.
 */
class MainViewModel : ViewModel() {
    var tab by mutableStateOf(HomeTab.MAIN)
        private set
    var icon by mutableIntStateOf(R.mipmap.ic_launcher)
        private set

    /** The loading spinner while the settings open. */
    var busy by mutableStateOf(false)

    var news by mutableStateOf<News?>(null)
        private set

    /** Incremented when the custom buttons and the car may have changed: the tabs are rebuilt. */
    var refresh by mutableIntStateOf(0)
        private set

    var aaDemoActive by mutableStateOf(false)

    /** The demo mode is on (the menu shows "Stop demo"). */
    var demoActive by mutableStateOf(false)

    var disclaimerShown = false
    var startupHandled = false

    init {
        viewModelScope.launch { news = CanZeApplication.container.newsRepository.latest() }
    }

    fun showTab(tab: HomeTab) {
        this.tab = tab
        icon = HomeIcons.forTab(tab, icon)
    }

    fun rebuildMenu() {
        refresh++
    }
}
