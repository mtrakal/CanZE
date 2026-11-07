package lu.fisch.canze.ui.navigation

import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import lu.fisch.canze.R
import lu.fisch.canze.activities.BatteryActivity
import lu.fisch.canze.activities.BrakingActivity
import lu.fisch.canze.activities.DrivingActivity
import lu.fisch.canze.activities.FieldTestActivity
import lu.fisch.canze.activities.PredictionActivity
import lu.fisch.canze.activities.SettingsCustomActivity
import lu.fisch.canze.activities.SpeedcontrolActivity
import lu.fisch.canze.activities.SummaryActivity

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
}

object Screens {
    /** Every screen, to find one by [id] (intent extras carry the id). */
    val all: List<Screen> = listOf(
        Screen.Battery,
        Screen.SettingsCustom,
        Screen.ThemeTokens,
        Screen.Braking,
        Screen.Driving,
        Screen.Speedcontrol,
        Screen.Summary,
        Screen.Prediction,
        Screen.FieldTest,
    )

    /** Activities replaced by a Compose screen: their buttons open [ComposeMainActivity] instead. */
    val byActivity: Map<Class<*>, Screen> = mapOf(
        BatteryActivity::class.java to Screen.Battery,
        SettingsCustomActivity::class.java to Screen.SettingsCustom,
        BrakingActivity::class.java to Screen.Braking,
        DrivingActivity::class.java to Screen.Driving,
        SpeedcontrolActivity::class.java to Screen.Speedcontrol,
        SummaryActivity::class.java to Screen.Summary,
        PredictionActivity::class.java to Screen.Prediction,
        FieldTestActivity::class.java to Screen.FieldTest,
    )

    fun id(screen: Screen): String = screen::class.java.simpleName

    fun byId(id: String?): Screen? = all.firstOrNull { id(it) == id }
}
