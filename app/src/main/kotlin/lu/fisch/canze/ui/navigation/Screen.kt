package lu.fisch.canze.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import lu.fisch.canze.R

/**
 * The Compose screens (Navigation 3 keys). A new screen gets a key here, an entry in [Screens.all]
 * and a branch in `ScreenContent`.
 */
@Serializable
@Immutable
sealed interface Screen : NavKey {
    /** App bar title (today's activity label). */
    @get:StringRes
    val title: Int

    /** Measurement screens connect the dongle when they open; settings screens must not. */
    val needsConnection: Boolean get() = true

    /** The main menu (four tabs); the root of the back stack. It connects nothing by itself. */
    @Serializable
    data object Home : Screen {
        override val title: Int get() = R.string.app_name
        override val needsConnection: Boolean get() = false
    }

    @Serializable
    data object Battery : Screen {
        override val title: Int get() = R.string.title_activity_battery
    }

    /** The settings (was `SettingsActivity`). */
    @Serializable
    data object Settings : Screen {
        override val title: Int get() = R.string.title_activity_settings
        override val needsConnection: Boolean get() = false
    }

    /** "Configure custom fragment" (was `SettingsCustomActivity`). */
    @Serializable
    data object SettingsCustom : Screen {
        override val title: Int get() = R.string.title_activity_settingscustom
        override val needsConnection: Boolean get() = false
    }

    @Serializable
    data object Firmware : Screen {
        override val title: Int get() = R.string.title_activity_firmware
    }

    @Serializable
    data object TwingoTest : Screen {
        override val title: Int get() = R.string.title_activity_twingo_test
    }

    @Serializable
    data object TwizyTest : Screen {
        override val title: Int get() = R.string.title_activity_twizy_test
    }

    @Serializable
    data object Research : Screen {
        override val title: Int get() = R.string.title_activity_research
    }

    @Serializable
    data object Tires : Screen {
        override val title: Int get() = R.string.title_activity_tires
    }

    /** Reading and writing ECU configuration (debug builds only for now). */
    @Serializable
    data object Expert : Screen {
        override val title: Int get() = R.string.button_ExpertMode
    }

    /** Records the bus traffic of blocks of CAN ids (debug builds only). */
    @Serializable
    data object BusRecorder : Screen {
        override val title: Int get() = R.string.button_BusRecorder
    }

    @Serializable
    data object ServiceReports : Screen {
        override val title: Int get() = R.string.button_ServiceReports
    }

    /** The ECU definitions (DDT4All JSON) the user imports. */
    @Serializable
    data object Ddt : Screen {
        override val title: Int get() = R.string.button_Ddt
    }

    /** The design tokens; a debug screen to check the theme. */
    @Serializable
    data object ThemeTokens : Screen {
        override val title: Int get() = R.string.app_name
    }

    @Serializable
    data object ChargingTech : Screen {
        override val title: Int get() = R.string.title_activity_charging
    }

    @Serializable
    data object ChargingHist : Screen {
        override val title: Int get() = R.string.title_activity_charging_history
    }

    @Serializable
    data object HeatmapBatcomp : Screen {
        override val title: Int get() = R.string.title_activity_heatmap_bat
    }

    @Serializable
    data object HeatmapCellvoltage : Screen {
        override val title: Int get() = R.string.title_activity_heatmap_cellvoltage
    }

    @Serializable
    data object Charging : Screen {
        override val title: Int get() = R.string.title_activity_charging
    }

    @Serializable
    data object Braking : Screen {
        override val title: Int get() = R.string.title_activity_braking
    }

    @Serializable
    data object Driving : Screen {
        override val title: Int get() = R.string.title_activity_driving
    }

    /** The landscape driving HUD (opened from the driving screen, or by its own intent). */
    @Serializable
    data object DrivingHud : Screen {
        override val title: Int get() = R.string.title_driving_hud
    }

    @Serializable
    data object Speedcontrol : Screen {
        override val title: Int get() = R.string.title_activity_speedcontrol
    }

    @Serializable
    data object Summary : Screen {
        override val title: Int get() = R.string.title_activity_summary
    }

    @Serializable
    data object Prediction : Screen {
        override val title: Int get() = R.string.title_activity_prediction
    }

    @Serializable
    data object FieldTest : Screen {
        override val title: Int get() = R.string.title_activity_fieldtest
    }

    @Serializable
    data object Dtc : Screen {
        override val title: Int get() = R.string.title_activity_dtc
    }

    @Serializable
    data object AllData : Screen {
        override val title: Int get() = R.string.title_activity_alldata
    }

    @Serializable
    data object ElmTest : Screen {
        override val title: Int get() = R.string.title_activity_elm_test
    }

    /** CanSee dongle settings (was `CanSeeActivity`, opened from the settings). */
    @Serializable
    data object CanSee : Screen {
        override val title: Int get() = R.string.title_activity_can_see
        override val needsConnection: Boolean get() = false
    }

    /** Data logger settings (was `LoggingActivity`, opened from the settings; no label: the app name). */
    @Serializable
    data object Logging : Screen {
        override val title: Int get() = R.string.app_name
        override val needsConnection: Boolean get() = false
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
        Screen.Home,
        Screen.Battery,
        Screen.Settings,
        Screen.SettingsCustom,
        Screen.ThemeTokens,
        Screen.ChargingTech,
        Screen.ChargingHist,
        Screen.HeatmapBatcomp,
        Screen.HeatmapCellvoltage,
        Screen.Charging,
        Screen.Firmware,
        Screen.TwingoTest,
        Screen.TwizyTest,
        Screen.Research,
        Screen.Tires,
        Screen.Expert,
        Screen.ServiceReports,
        Screen.Ddt,
        Screen.BusRecorder,
        Screen.Braking,
        Screen.Driving,
        Screen.DrivingHud,
        Screen.Speedcontrol,
        Screen.Summary,
        Screen.Prediction,
        Screen.FieldTest,
        Screen.Dtc,
        Screen.AllData,
        Screen.ElmTest,
        Screen.CanSee,
        Screen.Logging,
        Screen.ChargingGraph,
        Screen.LeakCurrents,
        Screen.Dash,
        Screen.Range,
        Screen.Consumption,
        Screen.ClimaTech,
        Screen.AuxBattTech,
        Screen.Widget,
    )

    fun id(screen: Screen): String = screen::class.java.simpleName

    fun byId(id: String?): Screen? = all.firstOrNull { id(it) == id }
}
