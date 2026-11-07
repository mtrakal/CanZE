package lu.fisch.canze.ui.navigation

import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import lu.fisch.canze.R
import lu.fisch.canze.activities.AuxBattTechActivity
import lu.fisch.canze.activities.BatteryActivity
import lu.fisch.canze.activities.ChargingGraphActivity
import lu.fisch.canze.activities.ClimaTechActivity
import lu.fisch.canze.activities.ConsumptionActivity
import lu.fisch.canze.activities.DashActivity
import lu.fisch.canze.activities.LeakCurrentsActivity
import lu.fisch.canze.activities.RangeActivity
import lu.fisch.canze.activities.SettingsCustomActivity
import lu.fisch.canze.activities.WidgetActivity

/**
 * The Compose screens (Navigation 3 keys). A screen converted from an Activity gets a key here,
 * an entry in [Screens.byActivity] and a branch in `ScreenContent`.
 */
@Serializable
sealed interface Screen : NavKey {
    /** App bar title (today's activity label). */
    @get:StringRes
    val title: Int

    /** Measurement screens connect the dongle when they open; settings screens must not. */
    val needsConnection: Boolean get() = true

    @Serializable
    data object Battery : Screen {
        override val title: Int get() = R.string.title_activity_battery
    }

    /** "Configure custom fragment" (was `SettingsCustomActivity`). */
    @Serializable
    data object SettingsCustom : Screen {
        override val title: Int get() = R.string.title_activity_settingscustom
        override val needsConnection: Boolean get() = false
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

    @Serializable
    data object Range : Screen {
        override val title: Int get() = R.string.title_activity_range
    }

    @Serializable
    data object Consumption : Screen {
        override val title: Int get() = R.string.title_activity_consumption
    }

    @Serializable
    data object ClimaTech : Screen {
        override val title: Int get() = R.string.title_activity_clima_tech
    }

    @Serializable
    data object AuxBattTech : Screen {
        override val title: Int get() = R.string.title_activity_auxbatt
    }

    @Serializable
    data object Widget : Screen {
        override val title: Int get() = R.string.title_activity_widget
    }
}

object Screens {
    /** Every screen, to find one by [id] (intent extras carry the id). */
    val all: List<Screen> = listOf(
        Screen.Battery,
        Screen.SettingsCustom,
        Screen.ThemeTokens,
        Screen.ChargingGraph,
        Screen.LeakCurrents,
        Screen.Dash,
        Screen.Range,
        Screen.Consumption,
        Screen.ClimaTech,
        Screen.AuxBattTech,
        Screen.Widget,
    )

    /** Activities replaced by a Compose screen: their buttons open [ComposeMainActivity] instead. */
    val byActivity: Map<Class<*>, Screen> = mapOf(
        BatteryActivity::class.java to Screen.Battery,
        SettingsCustomActivity::class.java to Screen.SettingsCustom,
        ChargingGraphActivity::class.java to Screen.ChargingGraph,
        LeakCurrentsActivity::class.java to Screen.LeakCurrents,
        DashActivity::class.java to Screen.Dash,
        RangeActivity::class.java to Screen.Range,
        ConsumptionActivity::class.java to Screen.Consumption,
        ClimaTechActivity::class.java to Screen.ClimaTech,
        AuxBattTechActivity::class.java to Screen.AuxBattTech,
        WidgetActivity::class.java to Screen.Widget,
    )

    fun id(screen: Screen): String = screen::class.java.simpleName

    fun byId(id: String?): Screen? = all.firstOrNull { id(it) == id }
}
