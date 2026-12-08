package lu.fisch.canze.classes

object Sid {
    const val DriverBrakeWheel_Torque_Request: String = "130.44" // UBP braking wheel torque the driver wants
    const val MeanEffectiveTorque: String = "186.16"
    const val Pedal: String = "186.40" // EVC
    const val Coasting_Torque: String = "18a.27"
    const val TotalPotentialResistiveWheelsTorque: String = "1f8.16" // UBP 10ms
    const val ElecBrakeWheelsTorqueApplied: String = "1f8.28" // 10ms
    const val Aux12A: String = "1fd.0"
    const val VehicleState: String = "35c.5"
    const val SoC: String = "42e.0" // EVC
    const val EngineFanSpeed: String = "42e.20"
    const val ACPilotAmps: String = "42e.38"
    const val ChargingPower: String = "42e.56"
    const val HvCoolingState: String = "430.38"
    const val HvEvaporationTemp: String = "430.40"
    const val BatteryConditioningMode: String = "432.36"
    const val ClimaLoopMode: String = "42a.48"
    const val UserSoC: String = "42e.0"
    const val AvailableChargingPower: String = "427.40"
    const val AvailableEnergy: String = "427.49"
    const val HvTemp: String = "42e.44"
    const val RealSpeed: String = "5d7.0" // ESC-ABS
    const val AuxStatus: String = "638.37"
    const val WorstAverageConsumption: String = "62d.0"
    const val BestAverageConsumption: String = "62d.10"
    const val PlugConnected: String = "654.2"
    const val RangeEstimate: String = "654.42"
    const val AverageConsumption: String = "654.52"
    const val ChargingStatusDisplay: String = "65b.41"
    const val TireSpdPresMisadaption: String = "673.0"
    const val TireRRState: String = "673.2"
    const val TireRLState: String = "673.5"
    const val TireFRState: String = "673.8"
    const val TireFLState: String = "673.11"
    const val TireRRPressure: String = "673.16"
    const val TireRLPressure: String = "673.24"
    const val TireFRPressure: String = "673.32"
    const val TireFLPressure: String = "673.40"
    const val HeaterSetpoint: String = "699.8"

    const val ThermalComfortPower: String = "764.6143.88"
    const val Pressure: String = "764.6143.134"
    const val OH_ClimTempDisplay: String = "764.6145.29"

    const val TpmsState: String = "765.6171.16"

    const val BcbTesterInit: String = "793.50c0.0"
    const val BcbTesterAwake: String = "793.7e01.0"
    const val BcbVersion: String = "793.6180.144"
    const val Phase1currentRMS: String = "793.622001.24"
    const val MainsCurrentType: String = "793.625017.29"
    const val ACPilotDutyCycle: String = "793.625026.24"
    const val PhaseVoltage1: String = "793.62502c.24" // Raw
    const val PhaseVoltage2: String = "793.62502d.24"
    const val PhaseVoltage3: String = "793.62502e.24"
    const val Phase2CurrentRMS: String = "793.62503a.24" // Raw <= this seems to be instant DC coupled value
    const val Phase3CurrentRMS: String = "793.62503b.24"
    const val InterPhaseVoltage12: String = "793.62503f.24" // Measured
    const val InterPhaseVoltage23: String = "793.625041.24"
    const val InterPhaseVoltage31: String = "793.625042.24"
    const val MainsActivePower: String = "793.62504a.24"
    const val GroundResistance: String = "793.625062.24"
    const val SupervisorState: String = "793.625063.24"
    const val CompletionStatus: String = "793.625064.24"

    const val MaxCharge: String = "7bb.6101.336"
    const val RealSoC: String = "7bb.6103.192"
    const val AverageBatteryTemperature: String = "7bb.6104.600" // (LBC)
    const val Preamble_CompartmentTemperatures: String = "7bb.6104." // (LBC)
    const val Preamble_BalancingBytes: String = "7bb.6107."
    const val Preamble_CellVoltages1: String = "7bb.6141." // (LBC)
    const val Preamble_CellVoltages2: String = "7bb.6142." // (LBC)
    const val HvKilometers: String = "7bb.6161.96"
    const val Total_kWh: String = "7bb.6161.120"
    const val BatterySerial: String = "7bb.6162.16" // EVC
    const val Counter_Full: String = "7bb.6166.48"
    const val Counter_Partial: String = "7bb.6166.64"

    const val HydraulicTorqueRequest: String = "7bc.624b7d.28" // Total Hydraulic brake wheels torque request

    const val CCSEVRequestState: String = "7c8.620326.28"
    const val CCSEVReady: String = "7c8.620329.31"
    const val CCSEVSEState: String = "7c8.62032c.28"
    const val CCSEVSECurrentLimitReached: String = "7c8.62032d.31"
    const val CCSEVSEPowerLimitReached: String = "7c8.620334.31"
    const val CCSEVSEPresentCurrent: String = "7c8.620335.24"
    const val CCSEVSEPresentVoltage: String = "7c8.620336.24"
    const val CCSEVSEVoltageLimitReaced: String = "7c8.620337.31"
    const val CCSFailureStatus: String = "7c8.62033b.24"
    const val CCSCPLCComStatus: String = "7c8.62033a.28"
    const val CCSEVSEStatus: String = "7c8.62033c.24"

    const val EVC: String = "7ec.5003.0" // EVC open Note we use 7ec as the EVC has custom SID codes for older model compatilbility
    const val Aux12V: String = "7ec.622005.24"
    const val EVC_Odometer: String = "7ec.622006.24"
    const val TorqueRequest: String = "7ec.622243.24"
    const val DcLoad: String = "7ec.623028.24"
    const val TractionBatteryVoltage: String = "7ec.623203.24"
    const val TractionBatteryCurrent: String = "7ec.623204.24"
    const val SOH: String = "7ec.623206.24"
    const val Preamble_KM: String = "7ec.6233d4." // 240 - 24
    const val Preamble_END: String = "7ec.6233d5." //  96 -  8
    const val Preamble_TYP: String = "7ec.6233d6." //  96 -  8
    const val Preamble_SOC: String = "7ec.6233d7." // 168 - 16
    const val Preamble_TMP: String = "7ec.6233d8." //  96 -  8
    const val Preamble_DUR: String = "7ec.6233d9." // 168 - 16
    const val TripMeterB: String = "7ec.6233de.24"
    const val TripEnergyB: String = "7ec.6233dd.24"
    const val CurrentUnderLoad: String = "7ec.623484.24" // Current measurement given by BCS Battery Current Sensor
    const val VoltageUnderLoad: String = "7ec.623485.24" // Voltage measurement given by BCS Battery Current Sensor
    const val PtcRelay1: String = "7ec.623498.31"
    const val PtcRelay2: String = "7ec.62349a.31"
    const val PtcRelay3: String = "7ec.62349c.31"

    const val PEBTorque: String = "77e.623025.24"

    const val Instant_Consumption: String = "800.6100.24"
    const val FrictionTorque: String = "800.6101.24"
    const val DcPowerIn: String = "800.6103.24" // Virtual field
    const val DcPowerOut: String = "800.6109.24"
    const val ElecBrakeTorque: String = "800.610a.24"
    const val TotalPositiveTorque: String = "800.610b.24"
    const val TotalNegativeTorque: String = "800.610c.24"
    const val ACPilot: String = "800.610d.24"

    const val CCSEVSEMaxPower: String = "18daf1da.623006.24"
    const val CCSEVSEMaxVoltage: String = "18daf1da.623008.24"
    const val CCSEVSEMaxCurrent: String = "18daf1da.62300a.24"

    const val Total_Regen_kWh: String = "18daf1db.629247.24" // Ph2 only (for now)

    // Dacia Spring (assets/Spring). Most Spring data is read by ISO-TP from the EVC (7ec)
    const val ACSPilotDutyCycle: String = "776.625026.24" // DCDC
    const val BCBInternalTemp: String = "7ec.62310a.24"
    const val BCBWaterTemp: String = "7ec.623109.25"
    const val ClimACCompressorAuth: String = "7ec.623435.30"
    const val ClimACCompressorError: String = "7ec.623439.30"
    const val ClimACCompressorInterlock: String = "7ec.623377.30"
    const val ClimACCompressorRPM: String = "7ec.623436.24"
    const val ClimACCompressorState: String = "7ec.62343b.30"
    const val ClimACCompressorTemp: String = "7ec.623438.24"
    const val ClimACCompressorVoltage: String = "7ec.623437.24"
    const val ClimACConsumption: String = "7ec.6233a7.24"
    const val ClimBlowerSpeed: String = "7ec.6233a4.24"
    const val ETSState: String = "7ec.62332b.29"
    const val EngineFanSpeedCounter: String = "7ec.6233f7.24"
    const val FanActivation: String = "7ec.6233a8.24"
    const val FanCabinStatus: String = "7ec.62332a.31"
    const val FreonPressure: String = "7ec.623376.24"
    const val HeatWaterTemp: String = "7ec.623307.24"
    const val HVSoC: String = "7ec.622002.24"
    const val OHS_ClimTempDisplay: String = "7ec.62352e.24"
    const val ExternalTemp: String = "763.62200c.24" // TDB
    const val RealOdometer: String = "763.62f0d0.24" // TDB
    const val SOHAvg: String = "658.33"
    const val Total_Spring_Regen_kWh: String = "7bb.629247.24"
}
