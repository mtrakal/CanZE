package lu.fisch.canze.ui.navigation

import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import lu.fisch.canze.R
import lu.fisch.canze.activities.AllDataActivity
import lu.fisch.canze.activities.AuxBattTechActivity
import lu.fisch.canze.activities.BatteryActivity
import lu.fisch.canze.activities.BrakingActivity
import lu.fisch.canze.activities.CanSeeActivity
import lu.fisch.canze.activities.ChargingActivity
import lu.fisch.canze.activities.ChargingGraphActivity
import lu.fisch.canze.activities.ChargingHistActivity
import lu.fisch.canze.activities.ChargingTechActivity
import lu.fisch.canze.activities.ClimaTechActivity
import lu.fisch.canze.activities.ConsumptionActivity
import lu.fisch.canze.activities.DashActivity
import lu.fisch.canze.activities.DrivingActivity
import lu.fisch.canze.activities.DtcActivity
import lu.fisch.canze.activities.ElmTestActivity
import lu.fisch.canze.activities.FieldTestActivity
import lu.fisch.canze.activities.FirmwareActivity
import lu.fisch.canze.activities.HeatmapBatcompActivity
import lu.fisch.canze.activities.HeatmapCellvoltageActivity
import lu.fisch.canze.activities.LeakCurrentsActivity
import lu.fisch.canze.activities.LoggingActivity
import lu.fisch.canze.activities.PredictionActivity
import lu.fisch.canze.activities.RangeActivity
import lu.fisch.canze.activities.ResearchActivity
import lu.fisch.canze.activities.SettingsActivity
import lu.fisch.canze.activities.SettingsCustomActivity
import lu.fisch.canze.activities.SpeedcontrolActivity
import lu.fisch.canze.activities.SummaryActivity
import lu.fisch.canze.activities.TiresActivity
import lu.fisch.canze.activities.TwingoTestActivity
import lu.fisch.canze.activities.TwizyTestActivity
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
        Screen.Braking,
        Screen.Driving,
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

    /** Activities replaced by a Compose screen: their buttons open [ComposeMainActivity] instead. */
    val byActivity: Map<Class<*>, Screen> = mapOf(
        BatteryActivity::class.java to Screen.Battery,
        SettingsActivity::class.java to Screen.Settings,
        SettingsCustomActivity::class.java to Screen.SettingsCustom,
        ChargingTechActivity::class.java to Screen.ChargingTech,
        ChargingHistActivity::class.java to Screen.ChargingHist,
        HeatmapBatcompActivity::class.java to Screen.HeatmapBatcomp,
        HeatmapCellvoltageActivity::class.java to Screen.HeatmapCellvoltage,
        ChargingActivity::class.java to Screen.Charging,
        FirmwareActivity::class.java to Screen.Firmware,
        TwingoTestActivity::class.java to Screen.TwingoTest,
        TwizyTestActivity::class.java to Screen.TwizyTest,
        ResearchActivity::class.java to Screen.Research,
        TiresActivity::class.java to Screen.Tires,
        BrakingActivity::class.java to Screen.Braking,
        DrivingActivity::class.java to Screen.Driving,
        SpeedcontrolActivity::class.java to Screen.Speedcontrol,
        SummaryActivity::class.java to Screen.Summary,
        PredictionActivity::class.java to Screen.Prediction,
        FieldTestActivity::class.java to Screen.FieldTest,
        DtcActivity::class.java to Screen.Dtc,
        AllDataActivity::class.java to Screen.AllData,
        ElmTestActivity::class.java to Screen.ElmTest,
        CanSeeActivity::class.java to Screen.CanSee,
        LoggingActivity::class.java to Screen.Logging,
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
