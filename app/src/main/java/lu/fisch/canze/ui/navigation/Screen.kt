package lu.fisch.canze.ui.navigation

import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import lu.fisch.canze.R
import lu.fisch.canze.activities.BatteryActivity
import lu.fisch.canze.activities.ChargingGraphActivity
import lu.fisch.canze.activities.DashActivity
import lu.fisch.canze.activities.LeakCurrentsActivity

/**
 * The Compose screens (Navigation 3 keys). A screen converted from an Activity gets a key here,
 * an entry in [Screens.byActivity] and a branch in `ScreenContent`.
 */
@Serializable
sealed interface Screen : NavKey {
    /** App bar title (today's activity label). */
    @get:StringRes
    val title: Int

    @Serializable
    data object Battery : Screen {
        override val title: Int get() = R.string.title_activity_battery
    }

    /** The design tokens; a debug screen to check the theme. */
    @Serializable
    data object ThemeTokens : Screen {
        override val title: Int get() = R.string.app_name
    }

    @Serializable
    data object ChargingGraph : Screen {
        override val title: Int get() = R.string.title_activity_charging_graph
    }

    @Serializable
    data object LeakCurrents : Screen {
        override val title: Int get() = R.string.title_activity_leakCurrents
    }

    @Serializable
    data object Dash : Screen {
        override val title: Int get() = R.string.title_activity_dash
    }
}

object Screens {
    /** Every screen, to find one by [id] (intent extras carry the id). */
    val all: List<Screen> = listOf(
        Screen.Battery,
        Screen.ThemeTokens,
        Screen.ChargingGraph,
        Screen.LeakCurrents,
        Screen.Dash,
    )

    /** Activities replaced by a Compose screen: their buttons open [ComposeMainActivity] instead. */
    val byActivity: Map<Class<*>, Screen> = mapOf(
        BatteryActivity::class.java to Screen.Battery,
        ChargingGraphActivity::class.java to Screen.ChargingGraph,
        LeakCurrentsActivity::class.java to Screen.LeakCurrents,
        DashActivity::class.java to Screen.Dash,
    )

    fun id(screen: Screen): String = screen::class.java.simpleName

    fun byId(id: String?): Screen? = all.firstOrNull { id(it) == id }
}
