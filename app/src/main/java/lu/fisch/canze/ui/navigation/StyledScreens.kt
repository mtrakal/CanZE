package lu.fisch.canze.ui.navigation

import androidx.compose.runtime.Composable
import lu.fisch.canze.domain.settings.ThemeMode
import lu.fisch.canze.domain.settings.UiStyle
import lu.fisch.canze.ui.auxbatt.AuxBattTechRoute
import lu.fisch.canze.ui.auxbatt.ModernAuxBattTechRoute
import lu.fisch.canze.ui.braking.BrakingRoute
import lu.fisch.canze.ui.braking.ModernBrakingRoute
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
import lu.fisch.canze.ui.heatmap.HeatmapBatcompRoute
import lu.fisch.canze.ui.heatmap.HeatmapCellvoltageRoute
import lu.fisch.canze.ui.heatmap.ModernHeatmapBatcompRoute
import lu.fisch.canze.ui.heatmap.ModernHeatmapCellvoltageRoute
import lu.fisch.canze.ui.leakcurrents.LeakCurrentsRoute
import lu.fisch.canze.ui.leakcurrents.ModernLeakCurrentsRoute
import lu.fisch.canze.ui.prediction.ModernPredictionRoute
import lu.fisch.canze.ui.prediction.PredictionRoute
import lu.fisch.canze.ui.range.ModernRangeRoute
import lu.fisch.canze.ui.range.RangeRoute
import lu.fisch.canze.ui.speedcontrol.ModernSpeedcontrolRoute
import lu.fisch.canze.ui.speedcontrol.SpeedcontrolRoute
import lu.fisch.canze.ui.summary.ModernSummaryRoute
import lu.fisch.canze.ui.summary.SummaryRoute
import lu.fisch.canze.ui.tires.ModernTiresRoute
import lu.fisch.canze.ui.tires.TiresRoute

/** The screens with a classic and a modern route of the same signature, by [uiStyle]; nothing for any other screen. */
@Composable
internal fun StyledScreen(screen: Screen, uiStyle: UiStyle, themeMode: ThemeMode, onBack: () -> Unit, onBluetoothClick: () -> Unit) {
    when (screen) {
        Screen.HeatmapBatcomp -> StyledEntry(uiStyle, themeMode, { HeatmapBatcompRoute(onBack, onBluetoothClick) }) {
            ModernHeatmapBatcompRoute(onBack, onBluetoothClick)
        }

        Screen.HeatmapCellvoltage -> StyledEntry(uiStyle, themeMode, { HeatmapCellvoltageRoute(onBack, onBluetoothClick) }) {
            ModernHeatmapCellvoltageRoute(onBack, onBluetoothClick)
        }

        Screen.Charging -> StyledEntry(uiStyle, themeMode, { ChargingRoute(onBack, onBluetoothClick) }) {
            ModernChargingRoute(onBack, onBluetoothClick)
        }

        Screen.Tires -> StyledEntry(uiStyle, themeMode, { TiresRoute(onBack, onBluetoothClick) }) {
            ModernTiresRoute(onBack, onBluetoothClick)
        }

        Screen.Braking -> StyledEntry(uiStyle, themeMode, { BrakingRoute(onBack, onBluetoothClick) }) {
            ModernBrakingRoute(onBack, onBluetoothClick)
        }

        Screen.Speedcontrol -> StyledEntry(uiStyle, themeMode, { SpeedcontrolRoute(onBack, onBluetoothClick) }) {
            ModernSpeedcontrolRoute(onBack, onBluetoothClick)
        }

        Screen.LeakCurrents -> StyledEntry(uiStyle, themeMode, { LeakCurrentsRoute(onBack, onBluetoothClick) }) {
            ModernLeakCurrentsRoute(onBack, onBluetoothClick)
        }

        Screen.Range -> StyledEntry(uiStyle, themeMode, { RangeRoute(onBack, onBluetoothClick) }) {
            ModernRangeRoute(onBack, onBluetoothClick)
        }

        Screen.Consumption -> StyledEntry(uiStyle, themeMode, { ConsumptionRoute(onBack, onBluetoothClick) }) {
            ModernConsumptionRoute(onBack, onBluetoothClick)
        }

        Screen.ClimaTech -> StyledEntry(uiStyle, themeMode, { ClimaTechRoute(onBack, onBluetoothClick) }) {
            ModernClimaTechRoute(onBack, onBluetoothClick)
        }

        Screen.AuxBattTech -> StyledEntry(uiStyle, themeMode, { AuxBattTechRoute(onBack, onBluetoothClick) }) {
            ModernAuxBattTechRoute(onBack, onBluetoothClick)
        }

        Screen.Summary -> StyledEntry(uiStyle, themeMode, { SummaryRoute(onBack, onBluetoothClick) }) {
            ModernSummaryRoute(onBack, onBluetoothClick)
        }

        Screen.Dash -> StyledEntry(uiStyle, themeMode, { DashRoute(onBack, onBluetoothClick) }) {
            ModernDashRoute(onBack, onBluetoothClick)
        }

        Screen.Prediction -> StyledEntry(uiStyle, themeMode, { PredictionRoute(onBack, onBluetoothClick) }) {
            ModernPredictionRoute(onBack, onBluetoothClick)
        }

        Screen.ChargingTech -> StyledEntry(uiStyle, themeMode, { ChargingTechRoute(onBack, onBluetoothClick) }) {
            ModernChargingTechRoute(onBack, onBluetoothClick)
        }

        Screen.ChargingGraph -> StyledEntry(uiStyle, themeMode, { ChargingGraphRoute(onBack, onBluetoothClick) }) {
            ModernChargingGraphRoute(onBack, onBluetoothClick)
        }

        Screen.ChargingHist -> StyledEntry(uiStyle, themeMode, { ChargingHistRoute(onBack, onBluetoothClick) }) {
            ModernChargingHistRoute(onBack, onBluetoothClick)
        }

        else -> Unit
    }
}
