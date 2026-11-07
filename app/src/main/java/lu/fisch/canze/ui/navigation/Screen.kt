package lu.fisch.canze.ui.navigation

import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import lu.fisch.canze.R
import lu.fisch.canze.activities.AllDataActivity
import lu.fisch.canze.activities.BatteryActivity
import lu.fisch.canze.activities.CanSeeActivity
import lu.fisch.canze.activities.DtcActivity
import lu.fisch.canze.activities.ElmTestActivity
import lu.fisch.canze.activities.LoggingActivity
import lu.fisch.canze.activities.SettingsCustomActivity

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
}

object Screens {
    /** Every screen, to find one by [id] (intent extras carry the id). */
    val all: List<Screen> = listOf(
        Screen.Battery,
        Screen.SettingsCustom,
        Screen.ThemeTokens,
        Screen.Dtc,
        Screen.AllData,
        Screen.ElmTest,
        Screen.CanSee,
        Screen.Logging,
    )

    /** Activities replaced by a Compose screen: their buttons open [ComposeMainActivity] instead. */
    val byActivity: Map<Class<*>, Screen> = mapOf(
        BatteryActivity::class.java to Screen.Battery,
        SettingsCustomActivity::class.java to Screen.SettingsCustom,
        DtcActivity::class.java to Screen.Dtc,
        AllDataActivity::class.java to Screen.AllData,
        ElmTestActivity::class.java to Screen.ElmTest,
        CanSeeActivity::class.java to Screen.CanSee,
        LoggingActivity::class.java to Screen.Logging,
    )

    fun id(screen: Screen): String = screen::class.java.simpleName

    fun byId(id: String?): Screen? = all.firstOrNull { id(it) == id }
}
