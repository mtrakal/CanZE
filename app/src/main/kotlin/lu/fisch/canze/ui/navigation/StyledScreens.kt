package lu.fisch.canze.ui.navigation

import androidx.compose.runtime.Composable
import lu.fisch.canze.domain.firmware.FirmwareKind
import lu.fisch.canze.domain.settings.ThemeMode
import lu.fisch.canze.domain.settings.UiStyle
import lu.fisch.canze.ui.alldata.AllDataRoute
import lu.fisch.canze.ui.alldata.ModernAllDataRoute
import lu.fisch.canze.ui.auxbatt.AuxBattTechRoute
import lu.fisch.canze.ui.auxbatt.ModernAuxBattTechRoute
import lu.fisch.canze.ui.braking.BrakingRoute
import lu.fisch.canze.ui.braking.ModernBrakingRoute
import lu.fisch.canze.ui.busrecord.BusRecorderRoute
import lu.fisch.canze.ui.cansee.CanSeeRoute
import lu.fisch.canze.ui.cansee.ModernCanSeeRoute
import lu.fisch.canze.ui.charging.ChargingHistRoute
import lu.fisch.canze.ui.charging.ChargingRoute
import lu.fisch.canze.ui.charging.ChargingTechRoute
import lu.fisch.canze.ui.charging.ModernChargingHistRoute
import lu.fisch.canze.ui.charging.ModernChargingRoute
import lu.fisch.canze.ui.charging.ModernChargingTechRoute
import lu.fisch.canze.ui.charginggraph.ChargingGraphRoute
import lu.fisch.canze.ui.charginggraph.ModernChargingGraphRoute
import lu.fisch.canze.ui.climatech.ClimaTechRoute
import lu.fisch.canze.ui.climatech.ModernClimaTechRoute
import lu.fisch.canze.ui.consumption.ConsumptionRoute
import lu.fisch.canze.ui.consumption.ModernConsumptionRoute
import lu.fisch.canze.ui.dash.DashRoute
import lu.fisch.canze.ui.dash.ModernDashRoute
import lu.fisch.canze.ui.ddt.DdtRoute
import lu.fisch.canze.ui.dtc.DtcRoute
import lu.fisch.canze.ui.dtc.ModernDtcRoute
import lu.fisch.canze.ui.elmtest.ElmTestRoute
import lu.fisch.canze.ui.elmtest.ModernElmTestRoute
import lu.fisch.canze.ui.expert.ExpertRoute
import lu.fisch.canze.ui.fieldtest.FieldTestRoute
import lu.fisch.canze.ui.fieldtest.ModernFieldTestRoute
import lu.fisch.canze.ui.firmware.FirmwareRoute
import lu.fisch.canze.ui.firmware.ModernFirmwareRoute
import lu.fisch.canze.ui.heatmap.HeatmapBatcompRoute
import lu.fisch.canze.ui.heatmap.HeatmapCellvoltageRoute
import lu.fisch.canze.ui.heatmap.ModernHeatmapBatcompRoute
import lu.fisch.canze.ui.heatmap.ModernHeatmapCellvoltageRoute
import lu.fisch.canze.ui.leakcurrents.LeakCurrentsRoute
import lu.fisch.canze.ui.leakcurrents.ModernLeakCurrentsRoute
import lu.fisch.canze.ui.logging.LoggingRoute
import lu.fisch.canze.ui.logging.ModernLoggingRoute
import lu.fisch.canze.ui.prediction.ModernPredictionRoute
import lu.fisch.canze.ui.prediction.PredictionRoute
import lu.fisch.canze.ui.range.ModernRangeRoute
import lu.fisch.canze.ui.range.RangeRoute
import lu.fisch.canze.ui.reports.ServiceReportsRoute
import lu.fisch.canze.ui.research.ModernResearchRoute
import lu.fisch.canze.ui.research.ResearchRoute
import lu.fisch.canze.ui.settings.CustomButtonsRoute
import lu.fisch.canze.ui.settings.SettingsRoute
import lu.fisch.canze.ui.speedcontrol.ModernSpeedcontrolRoute
import lu.fisch.canze.ui.speedcontrol.SpeedcontrolRoute
import lu.fisch.canze.ui.summary.ModernSummaryRoute
import lu.fisch.canze.ui.summary.SummaryRoute
import lu.fisch.canze.ui.theme.modern.ModernTheme
import lu.fisch.canze.ui.tires.ModernTiresRoute
import lu.fisch.canze.ui.tires.TiresRoute

/** A route of a screen: back and the Bluetooth icon. */
private typealias Route = @Composable (onBack: () -> Unit, onBluetoothClick: () -> Unit) -> Unit

/** The classic and the modern route of a screen. */
private class StyledRoutes(val classic: Route, val modern: Route)

/** The screens with a classic and a modern route, by [uiStyle]; [onOpen] opens another screen (from the settings). */
@Composable
internal fun StyledScreen(
    screen: Screen,
    uiStyle: UiStyle,
    themeMode: ThemeMode,
    onBack: () -> Unit,
    onBluetoothClick: () -> Unit,
    onOpen: (Screen) -> Unit,
) {
    val kind = FIRMWARE_KINDS[screen]
    val routes = STYLED_ROUTES[screen]
    when {
        kind != null -> StyledEntry(uiStyle, themeMode, { FirmwareRoute(screen, kind, onBack, onBluetoothClick) }) {
            ModernFirmwareRoute(screen, kind, onBack, onBluetoothClick)
        }

        routes != null -> StyledEntry(uiStyle, themeMode, { routes.classic(onBack, onBluetoothClick) }) {
            routes.modern(onBack, onBluetoothClick)
        }

        screen == Screen.Logging -> StyledEntry(uiStyle, themeMode, { LoggingRoute(onClose = onBack) }) { ModernLoggingRoute(onClose = onBack) }

        screen == Screen.Settings -> StyledEntry(uiStyle, themeMode, { SettingsRoute(onBack, onOpen) }) { SettingsRoute(onBack, onOpen, modern = true) }

        screen == Screen.SettingsCustom -> StyledEntry(uiStyle, themeMode, { CustomButtonsRoute(onBack) }) { CustomButtonsRoute(onBack, modern = true) }

        screen == Screen.Expert -> ModernTheme(themeMode) { ExpertRoute(onBack, onBluetoothClick) }

        screen == Screen.ServiceReports -> ModernTheme(themeMode) { ServiceReportsRoute(onBack, onBluetoothClick) }

        screen == Screen.Ddt -> ModernTheme(themeMode) { DdtRoute(onBack, onBluetoothClick) }

        screen == Screen.BusRecorder -> ModernTheme(themeMode) { BusRecorderRoute(onBack, onBluetoothClick) }

        screen == Screen.CanSee -> StyledEntry(uiStyle, themeMode, { CanSeeRoute(onClose = onBack) }) { ModernCanSeeRoute(onClose = onBack) }
    }
}

private val STYLED_ROUTES: Map<Screen, StyledRoutes> = mapOf(
    Screen.HeatmapBatcomp to StyledRoutes(
        { back, bluetooth -> HeatmapBatcompRoute(back, bluetooth) },
        { back, bluetooth -> ModernHeatmapBatcompRoute(back, bluetooth) },
    ),
    Screen.HeatmapCellvoltage to StyledRoutes(
        { back, bluetooth -> HeatmapCellvoltageRoute(back, bluetooth) },
        { back, bluetooth -> ModernHeatmapCellvoltageRoute(back, bluetooth) },
    ),
    Screen.Charging to StyledRoutes(
        { back, bluetooth -> ChargingRoute(back, bluetooth) },
        { back, bluetooth -> ModernChargingRoute(back, bluetooth) },
    ),
    Screen.Tires to StyledRoutes(
        { back, bluetooth -> TiresRoute(back, bluetooth) },
        { back, bluetooth -> ModernTiresRoute(back, bluetooth) },
    ),
    Screen.Braking to StyledRoutes(
        { back, bluetooth -> BrakingRoute(back, bluetooth) },
        { back, bluetooth -> ModernBrakingRoute(back, bluetooth) },
    ),
    Screen.Speedcontrol to StyledRoutes(
        { back, bluetooth -> SpeedcontrolRoute(back, bluetooth) },
        { back, bluetooth -> ModernSpeedcontrolRoute(back, bluetooth) },
    ),
    Screen.LeakCurrents to StyledRoutes(
        { back, bluetooth -> LeakCurrentsRoute(back, bluetooth) },
        { back, bluetooth -> ModernLeakCurrentsRoute(back, bluetooth) },
    ),
    Screen.Range to StyledRoutes(
        { back, bluetooth -> RangeRoute(back, bluetooth) },
        { back, bluetooth -> ModernRangeRoute(back, bluetooth) },
    ),
    Screen.Consumption to StyledRoutes(
        { back, bluetooth -> ConsumptionRoute(back, bluetooth) },
        { back, bluetooth -> ModernConsumptionRoute(back, bluetooth) },
    ),
    Screen.ClimaTech to StyledRoutes(
        { back, bluetooth -> ClimaTechRoute(back, bluetooth) },
        { back, bluetooth -> ModernClimaTechRoute(back, bluetooth) },
    ),
    Screen.AuxBattTech to StyledRoutes(
        { back, bluetooth -> AuxBattTechRoute(back, bluetooth) },
        { back, bluetooth -> ModernAuxBattTechRoute(back, bluetooth) },
    ),
    Screen.Summary to StyledRoutes(
        { back, bluetooth -> SummaryRoute(back, bluetooth) },
        { back, bluetooth -> ModernSummaryRoute(back, bluetooth) },
    ),
    Screen.Dash to StyledRoutes(
        { back, bluetooth -> DashRoute(back, bluetooth) },
        { back, bluetooth -> ModernDashRoute(back, bluetooth) },
    ),
    Screen.Prediction to StyledRoutes(
        { back, bluetooth -> PredictionRoute(back, bluetooth) },
        { back, bluetooth -> ModernPredictionRoute(back, bluetooth) },
    ),
    Screen.ChargingTech to StyledRoutes(
        { back, bluetooth -> ChargingTechRoute(back, bluetooth) },
        { back, bluetooth -> ModernChargingTechRoute(back, bluetooth) },
    ),
    Screen.ChargingGraph to StyledRoutes(
        { back, bluetooth -> ChargingGraphRoute(back, bluetooth) },
        { back, bluetooth -> ModernChargingGraphRoute(back, bluetooth) },
    ),
    Screen.ChargingHist to StyledRoutes(
        { back, bluetooth -> ChargingHistRoute(back, bluetooth) },
        { back, bluetooth -> ModernChargingHistRoute(back, bluetooth) },
    ),
    Screen.Dtc to StyledRoutes(
        { back, bluetooth -> DtcRoute(back, bluetooth) },
        { back, bluetooth -> ModernDtcRoute(back, bluetooth) },
    ),
    Screen.AllData to StyledRoutes(
        { back, bluetooth -> AllDataRoute(back, bluetooth) },
        { back, bluetooth -> ModernAllDataRoute(back, bluetooth) },
    ),
    Screen.ElmTest to StyledRoutes(
        { back, bluetooth -> ElmTestRoute(back, bluetooth) },
        { back, bluetooth -> ModernElmTestRoute(back, bluetooth) },
    ),
    Screen.Research to StyledRoutes(
        { back, bluetooth -> ResearchRoute(back, bluetooth) },
        { back, bluetooth -> ModernResearchRoute(back, bluetooth) },
    ),
    Screen.FieldTest to StyledRoutes(
        { back, bluetooth -> FieldTestRoute(back, bluetooth) },
        { back, bluetooth -> ModernFieldTestRoute(back, bluetooth) },
    ),
)

/** The firmware screen and the two test screens share one layout; the kind selects the behaviour. */
private val FIRMWARE_KINDS = mapOf(
    Screen.Firmware to FirmwareKind.FIRMWARE,
    Screen.TwingoTest to FirmwareKind.TWINGO,
    Screen.TwizyTest to FirmwareKind.TWIZY,
)
