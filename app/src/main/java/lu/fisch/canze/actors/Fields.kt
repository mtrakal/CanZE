/*
    CanZE
    Take a closer look at your ZE car

    Copyright (C) 2015 - The CanZE Team
    http://canze.fisch.lu

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or any
    later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/
/*
 * This class manages all know fields.
 * Actually only the simple fields from the free CAN stream are handled.
 */
package lu.fisch.canze.actors

import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import java.io.BufferedReader
import java.io.FileReader
import java.io.IOException
import java.util.Calendar
import java.util.Locale
import kotlin.Boolean
import kotlin.Exception
import kotlin.IndexOutOfBoundsException
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.also
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R
import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.classes.AppStrings
import lu.fisch.canze.classes.AppToast
import lu.fisch.canze.classes.Crashlytics
import lu.fisch.canze.classes.FieldLogger
import lu.fisch.canze.classes.Sid
import lu.fisch.canze.database.CanzeDataSource
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.domain.settings.AppConstants
import lu.fisch.canze.interfaces.VirtualFieldAction

/**
 * @author robertfisch test
 */
class Fields // private int car = CAR_ANY;
private constructor() {
    val allFields: ArrayList<Field> = ArrayList()
    private val fieldsBySid = HashMap<String?, Field?>()

    private var runningUsage = 0.0
    private var realRangeReference = Double.NaN
    private var realRangeReference2 = Double.NaN
    private var locationManager: LocationManager? = null
    private var locationListener: LocationListener? = null

    private fun addVirtualFields() {
        addVirtualFieldUsage()
        addVirtualFieldUsageLpf()
        addVirtualFieldFrictionTorque()
        // addVirtualFieldFrictionPower();
        addVirtualFieldElecBrakeTorque()
        addVirtualFieldTotalPositiveTorque()
        addVirtualFieldTotalNegativeTorque()
        addVirtualFieldDcPowerIn()
        addVirtualFieldDcPowerOut()
        addVirtualFieldHeaterSetpoint()
        addVirtualFieldRealRange()
        addVirtualFieldRealDelta()
        addVirtualFieldRealDeltaNoReset()
        addVirtualFieldPilotAmp()
    }

    // package-private for SpringAssetsTest
    fun addVirtualField(id: String) {
        when (id) {
            "6100" -> addVirtualFieldUsage()
            "6104" -> addVirtualFieldUsageLpf()
            "6101" -> addVirtualFieldFrictionTorque()
            "610a" -> addVirtualFieldElecBrakeTorque()
            "610b" -> addVirtualFieldTotalPositiveTorque()
            "610c" -> addVirtualFieldTotalNegativeTorque()
            "6103" -> addVirtualFieldDcPowerIn()
            "6109" -> addVirtualFieldDcPowerOut()
            "6105" -> addVirtualFieldHeaterSetpoint()
            "6106" -> addVirtualFieldRealRange()
            "6107" -> addVirtualFieldRealDelta()
            "6108" -> addVirtualFieldRealDeltaNoReset()
            "610d" -> addVirtualFieldPilotAmp()
            "610e" -> addVirtualFieldGps()
        }
    }

    fun selfPropel(id: String?, startStop: Boolean) {
        when (id) {
            "610e" -> virtualFieldPropelGps(startStop)
        }
    }

    private fun addVirtualFieldUsage() {
        // It would be easier use SID_Consumption = "1fd.48" (dash kWh) instead of V*A
        addVirtualFieldCommon(
            "6100",
            "kWh/100km",
            Sid.TractionBatteryVoltage + ";" + Sid.TractionBatteryCurrent + ";" + Sid.RealSpeed,
            VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                // get real speed
                var privateField: Field?
                if ((dependantFields.get(Sid.RealSpeed).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                val realSpeed = privateField!!.getValue()
                if (realSpeed < 0 || realSpeed > 150) return@VirtualFieldAction Double.NaN
                if (realSpeed < 5) return@VirtualFieldAction 0.0
                // get voltage
                if ((dependantFields.get(Sid.TractionBatteryVoltage).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                val dcVolt = privateField!!.getValue()
                // get current
                if ((dependantFields.get(Sid.TractionBatteryCurrent).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                val dcCur = privateField!!.getValue()
                if (dcVolt < 300 || dcVolt > 450 || dcCur < -200 || dcCur > 100) return@VirtualFieldAction Double.NaN
                // power in kW
                val dcPwr = dcVolt * dcCur / 1000.0
                val usage = -(Math.round(1000.0 * dcPwr / realSpeed) / 10.0)
                if (usage < -150) {
                    return@VirtualFieldAction -150.0
                } else if (usage > 150) {
                    return@VirtualFieldAction 150.0
                } else {
                    return@VirtualFieldAction usage
                }
            },
        )
    }

    private fun addVirtualFieldFrictionTorque() {
        if ((CanZeApplication.container.appState.altFieldsMode || CarInfo.isPh2) && !CarInfo.isSpring) {
            addVirtualFieldCommon(
                "6101",
                "Nm",
                Sid.HydraulicTorqueRequest,
                VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                    val privateField: Field?
                    if ((dependantFields.get(Sid.HydraulicTorqueRequest).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    -privateField!!.getValue()
                },
            )
        } else if (CarInfo.isSpring) {
            addVirtualFieldCommon(
                "6101",
                "Nm",
                Sid.MeanEffectiveTorque,
                VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                    val privateField: Field?
                    if ((dependantFields.get(Sid.MeanEffectiveTorque).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    -privateField!!.getValue()
                },
            )
        } else {
            addVirtualFieldCommon(
                "6101",
                "Nm",
                Sid.DriverBrakeWheel_Torque_Request + ";" + Sid.ElecBrakeWheelsTorqueApplied + ";" + Sid.Coasting_Torque,
                VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                    var privateField: Field?
                    if ((dependantFields.get(Sid.DriverBrakeWheel_Torque_Request).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val requestedTorque = privateField!!.getValue()
                    if ((dependantFields.get(Sid.ElecBrakeWheelsTorqueApplied).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val electricTorque = privateField!!.getValue()
                    if ((dependantFields.get(Sid.Coasting_Torque).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val coastingTorque = privateField!!.getValue()
                    requestedTorque - electricTorque - coastingTorque
                },
            )
        }
    }

    private fun addVirtualFieldElecBrakeTorque() {
        if (CanZeApplication.container.appState.altFieldsMode || CarInfo.isPh2 || CarInfo.isSpring) {
            addVirtualFieldCommon(
                "610a",
                "Nm",
                Sid.PEBTorque,
                VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                    val privateField: Field?
                    if ((dependantFields.get(Sid.PEBTorque).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val electricTorque = privateField!!.getValue() * CarInfo.REDUCTION
                    if (electricTorque <= 0) -electricTorque else 0.0
                },
            )
        } else {
            addVirtualFieldCommon(
                "610a",
                "Nm",
                Sid.ElecBrakeWheelsTorqueApplied + ";" + Sid.Coasting_Torque,
                VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                    var privateField: Field?
                    if ((dependantFields.get(Sid.ElecBrakeWheelsTorqueApplied).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val electricTorque = privateField!!.getValue()
                    if ((dependantFields.get(Sid.Coasting_Torque).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    electricTorque + (privateField!!.getValue() * CarInfo.REDUCTION)
                },
            )
        }
    }

    private fun addVirtualFieldTotalPositiveTorque() {
        if (CanZeApplication.container.appState.altFieldsMode || CarInfo.isPh2 || CarInfo.isSpring) {
            addVirtualFieldCommon(
                "610b",
                "Nm",
                Sid.PEBTorque,
                VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                    val privateField: Field?
                    if ((dependantFields.get(Sid.PEBTorque).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val pebTorque = privateField!!.getValue()
                    if (pebTorque >= 0) pebTorque * CarInfo.REDUCTION else 0.0
                },
            )
        } else {
            addVirtualFieldCommon(
                "610b",
                "Nm",
                Sid.MeanEffectiveTorque,
                VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                    val privateField: Field?
                    if ((dependantFields.get(Sid.MeanEffectiveTorque).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    privateField!!.getValue() * CarInfo.REDUCTION
                },
            )
        }
    }

    private fun addVirtualFieldTotalNegativeTorque() {
        if ((CanZeApplication.container.appState.altFieldsMode || CarInfo.isPh2) && !CarInfo.isSpring) {
            addVirtualFieldCommon(
                "610c",
                "Nm",
                Sid.PEBTorque + ";" + Sid.HydraulicTorqueRequest,
                VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                    var privateField: Field?
                    if ((dependantFields.get(Sid.HydraulicTorqueRequest).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val hydraulicTorqueRequest = privateField!!.getValue()
                    if ((dependantFields.get(Sid.PEBTorque).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val pebTorque = privateField!!.getValue()
                    if (pebTorque <= 0) -hydraulicTorqueRequest - pebTorque * CarInfo.REDUCTION else -hydraulicTorqueRequest
                },
            )
        } else if (CarInfo.isSpring) {
            // Spring has no hydraulic torque request, the EVC's final torque request stands in
            addVirtualFieldCommon(
                "610c",
                "Nm",
                Sid.PEBTorque + ";" + Sid.MeanEffectiveTorque,
                VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                    var privateField: Field?
                    if ((dependantFields.get(Sid.MeanEffectiveTorque).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val torqueRequest = privateField!!.getValue()
                    if ((dependantFields.get(Sid.PEBTorque).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val pebTorque = privateField!!.getValue()
                    if (pebTorque <= 0) -torqueRequest - pebTorque * CarInfo.REDUCTION else -torqueRequest
                },
            )
        } else {
            addVirtualFieldCommon(
                "610c",
                "Nm",
                Sid.DriverBrakeWheel_Torque_Request + ";" + Sid.Coasting_Torque,
                VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                    var privateField: Field?
                    if ((dependantFields.get(Sid.DriverBrakeWheel_Torque_Request).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val DriverBrakeWheel_Torque_Request = privateField!!.getValue()
                    if ((dependantFields.get(Sid.Coasting_Torque).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val Coasting_Torque = privateField!!.getValue() * CarInfo.REDUCTION
                    DriverBrakeWheel_Torque_Request + Coasting_Torque
                },
            )
        }
    }

    /*
    private void addVirtualFieldFrictionPower() {
        final String SID_DriverBrakeWheel_Torque_Request = "130.44"; //UBP braking wheel torque the driver wants
        final String SID_ElecBrakeWheelsTorqueApplied = "1f8.28"; //10ms
        final String SID_ElecEngineRPM = "1f8.40"; //10ms

        addVirtualFieldCommon("6102", "kW", SID_DriverBrakeWheel_Torque_Request + ";" + SID_ElecBrakeWheelsTorqueApplied + ";" + SID_ElecEngineRPM, new VirtualFieldAction() {
            @Override
            public double updateValue(HashMap<String, Field> dependantFields) {
                Field privateField;
                if ((privateField = dependantFields.get(SID_DriverBrakeWheel_Torque_Request)) == null) return Double.NaN;
                double torque = privateField.getValue();
                if ((privateField = dependantFields.get(SID_ElecBrakeWheelsTorqueApplied)) == null) return Double.NaN;
                torque -= privateField.getValue();
                if ((privateField = dependantFields.get(SID_ElecEngineRPM)) == null) return Double.NaN;
                return (torque * privateField.getValue() / CarInfo.REDUCTION);
                //return (dependantFields.get(SID_DriverBrakeWheel_Torque_Request).getValue() - dependantFields.get(SID_ElecBrakeWheelsTorqueApplied).getValue()) * dependantFields.get(SID_ElecEngineRPM).getValue() / CarInfo.REDUCTION;
            }
        });
    }
*/
    private fun addVirtualFieldDcPowerIn() {
        // positive = charging, negative = discharging. Unusable for consumption graphs
        addVirtualFieldCommon(
            "6103",
            "kW",
            Sid.TractionBatteryVoltage + ";" + Sid.TractionBatteryCurrent,
            VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                var privateField: Field?
                if ((dependantFields.get(Sid.TractionBatteryVoltage).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                val voltage = privateField!!.getValue()
                if ((dependantFields.get(Sid.TractionBatteryCurrent).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                (voltage * privateField!!.getValue() / 1000.0)
            },
        )
    }

    private fun addVirtualFieldDcPowerOut() {
        // positive = discharging, negative = charging. Unusable for charging graphs

        addVirtualFieldCommon(
            "6109",
            "kW",
            Sid.TractionBatteryVoltage + ";" + Sid.TractionBatteryCurrent,
            VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                var privateField: Field?
                if ((dependantFields.get(Sid.TractionBatteryVoltage).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                val voltage = privateField!!.getValue()
                if ((dependantFields.get(Sid.TractionBatteryCurrent).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                (voltage * privateField!!.getValue() / -1000.0)
            },
        )
    }

    private fun addVirtualFieldUsageLpf() {
        // It would be easier use SID_Consumption = "1fd.48" (dash kWh) instead of V*A
        // need to use real timer. Now the averaging is dependant on dongle speed
        val SID_VirtualUsage = "800.6100.24"

        addVirtualFieldCommon(
            "6104",
            "kWh/100km",
            SID_VirtualUsage,
            VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                val privateField: Field?
                if ((dependantFields.get(SID_VirtualUsage).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                val value = privateField!!.getValue()
                if (!java.lang.Double.isNaN(value)) {
                    val now = Calendar.getInstance().timeInMillis
                    var since: Long = now - start
                    if (since > 1000) since = 1000 // use a maximum of 1 second

                    start = now

                    val factor = since * 0.00005 // 0.05 per second
                    runningUsage = runningUsage * (1 - factor) + value * factor
                }
                runningUsage
            },
        )
    }

    private fun addVirtualFieldHeaterSetpoint() {
        if (CarInfo.isPh2 || CarInfo.isSpring) {
            val sid = if (CarInfo.isSpring) Sid.OHS_ClimTempDisplay else Sid.OH_ClimTempDisplay
            addVirtualFieldCommon(
                "6105",
                1,
                "°C",
                sid,
                VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                    val privateField: Field?
                    if ((dependantFields.get(sid).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val value = privateField!!.getValue()
                    if (value == 0.0) {
                        return@VirtualFieldAction Double.NaN
                    } else if (value == 4.0) {
                        return@VirtualFieldAction -10.0
                    } else if (value == 5.0) {
                        return@VirtualFieldAction 40.0
                    }
                    value
                },
            )
        } else if (CanZeApplication.container.appState.altFieldsMode) {
            addVirtualFieldCommon(
                "6105",
                "°C",
                Sid.OH_ClimTempDisplay,
                VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                    val privateField: Field?
                    if ((dependantFields.get(Sid.OH_ClimTempDisplay).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val value = privateField!!.getValue() / 2
                    if (value == 0.0) {
                        return@VirtualFieldAction Double.NaN
                    } else if (value == 4.0) {
                        return@VirtualFieldAction -10.0
                    } else if (value == 5.0) {
                        return@VirtualFieldAction 40.0
                    }
                    value
                },
            )
        } else {
            addVirtualFieldCommon(
                "6105",
                "°C",
                Sid.HeaterSetpoint,
                VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                    val privateField: Field?
                    if ((dependantFields.get(Sid.HeaterSetpoint).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val value = privateField!!.getValue()
                    if (value == 0.0) {
                        return@VirtualFieldAction Double.NaN
                    } else if (value == 4.0) {
                        return@VirtualFieldAction -10.0
                    } else if (value == 5.0) {
                        return@VirtualFieldAction 40.0
                    }
                    value
                },
            )
        }
    }

    private fun addVirtualFieldRealRange() {
        if (java.lang.Double.isNaN(realRangeReference)) realRangeReference = (CanzeDataSource.instance?.getLast(Sid.RangeEstimate) ?: Double.NaN)

        addVirtualFieldCommon(
            "6106",
            "km",
            Sid.EVC_Odometer + ";" + Sid.RangeEstimate,
            VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                var privateField: Field?
                if ((dependantFields.get(Sid.EVC_Odometer).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                val odo = privateField!!.getValue()
                if ((dependantFields.get(Sid.RangeEstimate).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                val gom = privateField!!.getValue()

                // timestamp of last inserted dot in MILLISECONDS
                val lastInsertedTime = (CanzeDataSource.instance?.getLastTime(Sid.RangeEstimate) ?: 0L)
                if ( // timeout of 15 minutes
                    (Calendar.getInstance().timeInMillis - lastInsertedTime > 15 * 60 * 1000) ||
                    java.lang.Double.isNaN(realRangeReference)
                ) {
                    if (!java.lang.Double.isNaN(gom) && !java.lang.Double.isNaN(odo)) {
                        realRangeReference = odo + gom
                        realRangeReference2 = odo + gom
                    }
                }

                if (java.lang.Double.isNaN(realRangeReference)) {
                    return@VirtualFieldAction Double.NaN
                }
                realRangeReference - odo
            },
        )
    }

    private fun addVirtualFieldRealDelta() {
        // get last value for realRange from internal database
        if (java.lang.Double.isNaN(realRangeReference)) {
            realRangeReference = (CanzeDataSource.instance?.getLast(Sid.RangeEstimate) ?: Double.NaN)
        }

        addVirtualFieldCommon(
            "6107",
            "km",
            Sid.EVC_Odometer + ";" + Sid.RangeEstimate,
            VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                var privateField: Field?
                if ((dependantFields.get(Sid.EVC_Odometer).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                val odo = privateField!!.getValue()
                if ((dependantFields.get(Sid.RangeEstimate).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                val gom = privateField!!.getValue()

                // AppLog.d("realRange ODO: "+odo);
                // AppLog.d("realRange GOM: "+gom);

                // timestamp of last inserted dot in MILLISECONDS
                val lastInsertedTime = (CanzeDataSource.instance?.getLastTime(Sid.RangeEstimate) ?: 0L)
                if ( // timeout of 15 minutes
                    (Calendar.getInstance().timeInMillis - lastInsertedTime > 15 * 60 * 1000) ||
                    java.lang.Double.isNaN(realRangeReference)
                ) {
                    if (!java.lang.Double.isNaN(gom) && !java.lang.Double.isNaN(odo)) {
                        realRangeReference = odo + gom
                    }
                }
                if (java.lang.Double.isNaN(realRangeReference)) {
                    return@VirtualFieldAction Double.NaN
                }
                var delta = realRangeReference - odo - gom
                if (delta > 12.0 || delta < -12.0) {
                    realRangeReference = odo + gom
                    delta = 0.0
                }
                delta
            },
        )
    }

    private fun addVirtualFieldRealDeltaNoReset() {
        // get last value for realRange from internal database
        if (java.lang.Double.isNaN(realRangeReference2)) {
            realRangeReference2 = (CanzeDataSource.instance?.getLast(Sid.RangeEstimate) ?: Double.NaN)
        }

        addVirtualFieldCommon(
            "6108",
            "km",
            Sid.EVC_Odometer + ";" + Sid.RangeEstimate,
            VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                var privateField: Field?
                if ((dependantFields.get(Sid.EVC_Odometer).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                val odo = privateField!!.getValue()
                if ((dependantFields.get(Sid.RangeEstimate).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                val gom = privateField!!.getValue()

                // AppLog.d("realRange ODO: "+odo);
                // AppLog.d("realRange GOM: "+gom);

                // timestamp of last inserted dot in MILLISECONDS
                val lastInsertedTime = (CanzeDataSource.instance?.getLastTime(Sid.RangeEstimate) ?: 0L)
                if ( // timeout of 15 minutes
                    (Calendar.getInstance().timeInMillis - lastInsertedTime > 15 * 60 * 1000) ||
                    java.lang.Double.isNaN(realRangeReference2)
                ) {
                    if (!java.lang.Double.isNaN(gom) && !java.lang.Double.isNaN(odo)) {
                        realRangeReference2 = odo + gom
                    }
                }
                if (java.lang.Double.isNaN(realRangeReference2)) {
                    return@VirtualFieldAction Double.NaN
                }
                var delta = realRangeReference2 - odo - gom
                if (delta > 500.0 || delta < -500.0) {
                    realRangeReference2 = odo + gom
                    delta = 0.0
                }
                delta
            },
        )
    }

    private fun addVirtualFieldPilotAmp() {
        if (CanZeApplication.container.appState.altFieldsMode || CarInfo.isPh2 || CarInfo.isSpring) {
            // Spring reads the pilot duty cycle from the DCDC, the others from the BCB
            val sid = if (CarInfo.isSpring) Sid.ACSPilotDutyCycle else Sid.ACPilotDutyCycle
            addVirtualFieldCommon(
                "610d",
                "A",
                sid,
                VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                    val privateField: Field?
                    if ((dependantFields.get(sid).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    val dutyCycle = privateField!!.getValue()
                    if (dutyCycle < 80.0) dutyCycle * 0.6 else (dutyCycle - 64.0) * 2.5
                },
            )
        } else {
            addVirtualFieldCommon(
                "610d",
                "A",
                Sid.ACPilotAmps,
                VirtualFieldAction { dependantFields: HashMap<String?, Field?> ->
                    val privateField: Field?
                    if ((dependantFields.get(Sid.ACPilotAmps).also { privateField = it }) == null) return@VirtualFieldAction Double.NaN
                    privateField!!.getValue()
                },
            )
        }
    }

    private inner class MyLocationListener : LocationListener {
        /*---------- Listener class to get coordinates ------------- */
        // https://stackoverflow.com/questions/1513485/how-do-i-get-the-current-gps-location-programmatically-in-android
        override fun onLocationChanged(loc: Location) {
            val gpsField = getBySID("800.610e.24")
            if (gpsField != null) {
                gpsField.setValue(String.format(Locale.US, "%.6f/%.6f/%.1f", loc.latitude, loc.longitude, loc.altitude))
                if (CanZeApplication.container.appState.fieldLogMode) FieldLogger.instance.log(gpsField.debugValue)
            }
        }

        override fun onProviderDisabled(provider: String) {}

        override fun onProviderEnabled(provider: String) {}

        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    private fun addVirtualFieldGps() {
        if (locationManager == null) {
            locationManager = CanZeApplication.container.appContext?.getSystemService(Context.LOCATION_SERVICE) as LocationManager?
            locationListener = MyLocationListener()
        }
        var gpsField = getBySID("800.610e.24")
        if (gpsField == null) {
            val frame = Frames.instance.getById(0x800) ?: return // frames not loaded yet
            gpsField = Field("", frame, 24.toShort(), 31.toShort(), 1.0, 0, 0, "coord", "610e", 0xaff.toShort(), "GPS", "")
            add(gpsField)
        }
    }

    private fun virtualFieldPropelGps(startStop: Boolean) {
        if (locationManager == null) return
        // yes I know, this is the brute force approach...
        try {
            if (startStop) {
                if (locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true) {
                    locationListener?.let { locationManager?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 5000, 10f, it) }
                } else {
                    AppToast.toast(AppConstants.TOAST_NONE.toInt(), "Can't start location. Please switch on location services")
                }
            } else {
                locationListener?.let { locationManager?.removeUpdates(it) }
            }
        } catch (e: SecurityException) {
            AppToast.toast(AppConstants.TOAST_NONE.toInt(), "Can't start location. Please give CanZE location permission")
        }
    }

    private fun addVirtualFieldCommon(virtualId: String?, unit: String?, dependantSids: String, virtualFieldAction: VirtualFieldAction?) {
        addVirtualFieldCommon(virtualId, 0, unit, dependantSids, virtualFieldAction)
    }

    private fun addVirtualFieldCommon(virtualId: String?, decimals: Int, unit: String?, dependantSids: String, virtualFieldAction: VirtualFieldAction?) {
        // create a list of field this new virtual field will depend on
        val dependantFields = HashMap<String?, Field?>()
        var allOk = true
        for (sid in dependantSids.split(";".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()) {
            val field = getBySID(sid)
            if (field != null) {
                if (field.responseId != "999999") {
                    dependantFields.put(sid, field)
                } else { // else not ok, but no error toast display. This is a temporary hack to avoid toast overload while fixing _FieldsPh2
                    allOk = false
                }
            } else {
                allOk = false
                AppToast.toast(
                    AppConstants.TOAST_NONE.toInt(),
                    String.format(Locale.getDefault(), AppStrings.getStringSingle(R.string.format_NoSid), "Fields", sid),
                )
            }
        }
        if (allOk) {
            val frame = Frames.instance.getById(0x800)
            if (frame == null) {
                AppToast.toast(AppConstants.TOAST_NONE.toInt(), "rame does not exist:0x800")
                AppLog.d("frame does not exist:0x800")
                return
            }
            val virtualField = VirtualField(virtualId, dependantFields, decimals, unit, virtualFieldAction)
            // a virtualfield is always ISO-TP, so we need to create a subframe for it
            var subFrame: Frame? = Frames.instance.getById(0x800, virtualField.responseId ?: "")
            if (subFrame == null) {
                subFrame = Frame(frame.fromId, frame.interval, frame.sendingEcu, virtualField.responseId, frame)
                Frames.instance.add(subFrame)
            }
            subFrame.addField(virtualField)
            virtualField.frame = subFrame
            // add it to the list of fields
            add(virtualField)
        }
    }

    // package-private for SpringAssetsTest
    fun fillOneLine(line: String) {
        var line = line
        if (line.contains("#")) line = line.substring(0, line.indexOf('#'))
        val tokens = line.split(",".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
        if (tokens.size > FIELD_OPTIONS) {
            val frameId = tokens[FIELD_ID].trim { it <= ' ' }.toInt(16)
            val frame: Frame? = Frames.instance.getById(frameId)
            if (frame == null) {
                AppLog.d("frame does not exist:" + tokens[FIELD_ID].trim { it <= ' ' })
            } else {
                if (frameId < 0x800 || frameId > 0x8ff) {
                    val options = tokens[FIELD_OPTIONS].trim { it <= ' ' }.toShort(16)
                    // ensure this field matches the selected car
                    if ((options.toInt() and CarInfo.car) != 0 &&
                        (
                            !tokens[FIELD_RESPONSE_ID].trim { it <= ' ' }.startsWith("7") || tokens[FIELD_RESPONSE_ID].trim { it <= ' ' }
                                .lowercase(Locale.getDefault()).startsWith("7e")
                            )
                    ) {
                        // Create a new field object and fill his  data
                        // AppLog.d(tokens[FIELD_SID] + " " + tokens[FIELD_ID] + "." + tokens[FIELD_FROM] + "." + tokens[FIELD_RESPONSE_ID]);
                        try {
                            val field = Field(
                                tokens[FIELD_SID].trim { it <= ' ' },
                                frame,
                                tokens[FIELD_FROM].trim { it <= ' ' }.toShort(),
                                tokens[FIELD_TO].trim { it <= ' ' }.toShort(),
                                tokens[FIELD_RESOLUTION].trim { it <= ' ' }.toDouble(),
                                tokens[FIELD_DECIMALS].trim { it <= ' ' }.toInt(),
                                tokens[FIELD_OFFSET].trim { it <= ' ' }.toLong(),
                                tokens[FIELD_UNIT].trim { it <= ' ' },
                                tokens[FIELD_RESPONSE_ID].trim { it <= ' ' },
                                options,
                                if (tokens.size > FIELD_NAME) tokens[FIELD_NAME] else "",
                                if (tokens.size > FIELD_LIST) tokens[FIELD_LIST] else "",
                            )

                            // we are maintaining a list of all fields in a frame so we can very
                            // quickly update all fields when a message (=frame data) comes in
                            // note that for free frames a frame is identified by it's ID and itś definition
                            // is entirely given
                            // for an ISOTP frame (diagnostics) frame, the frame is just a skeleton and
                            // the definition is entirely dependant on the responseID. Therefor, when an
                            // ISOTP field is defined, new frames are created dynamically
                            if (field.isIsoTp) {
                                var subFrame: Frame? = Frames.instance.getById(frameId, field.responseId ?: "")
                                if (subFrame == null) {
                                    subFrame = Frame(frame.fromId, frame.interval, frame.sendingEcu, field.responseId, frame)
                                    Frames.instance.add(subFrame)
                                }
                                subFrame.addField(field)
                                field.frame = subFrame
                            } else {
                                frame.addField(field)
                            }

                            // add the field to the list of available fields
                            add(field)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                } else {
                    addVirtualField(tokens[FIELD_RESPONSE_ID].trim { it <= ' ' })
                }
            }
        }
    }

    private fun fillFromFile(filename: String?) {
        try {
            val bufferedReader = BufferedReader(FileReader(filename))
            // removed checking for non null bufferedReader, as file not found will thow an Exception
            // if (bufferedReader == null) {
            //    AppToast.toast(AppConstants.TOAST_NONE, "Can't access file " + filename);
            //    return;
            // }
            var line: String?
            while ((bufferedReader.readLine().also { line = it }) != null) fillOneLine(line!!)
            bufferedReader.close()
        } catch (e: IOException) {
            AppToast.toast(AppConstants.TOAST_NONE.toInt(), "Can't access file " + filename)
        }
    }

    private fun fillFromAsset(assetName: String?) {
        // Read text from asset
        val bufferedReader = AssetLoadHelper.getBufferedReaderFromAsset(assetName)
        if (bufferedReader == null) {
            AppToast.toast(AppConstants.TOAST_NONE.toInt(), "Can't access asset " + assetName)
            return
        }
        try {
            var line: String?
            while ((bufferedReader.readLine().also { line = it }) != null) fillOneLine(line!!)
            bufferedReader.close()
        } catch (e: IOException) {
            Crashlytics.logException(e)
        }
    }

    @JvmOverloads
    fun load(assetName: String = "") {
        allFields.clear()
        fieldsBySid.clear()

        // if settings were not done, no fields would be loaded from file, and then the system will
        // complain because it can't get register the virtual fields because it cannot find the
        // required dependantfields.
        if (CanZeApplication.container.device == null) return

        if (assetName == "") {
            fillFromAsset(this.defaultAssetName)
            addVirtualFields()
        } else if (assetName.startsWith("/")) {
            fillFromFile(assetName)
        } else {
            fillFromAsset(assetName)
            // if (assetName.startsWith("VFC")) {
            //    addVirtualFields();
            // }
        }
        CanZeApplication.container.applicationFields?.registerApplicationFields() // this registers i.e. speed for save driving mode
    }

    fun getBySID(sid: String?): Field? {
        if (sid == null) return null
        return fieldsBySid.get(sid.lowercase(Locale.getDefault()))
    }

    fun size(): Int = allFields.size

    fun get(index: Int): Field? {
        if (index < 0 || index >= allFields.size) return null
        // avoid a rare outofbounds crash when the settings are reloading values from the
        // SQL while another thread is loading the fields.
        try {
            return allFields.get(index)
        } catch (e: IndexOutOfBoundsException) {
            return null
        }
    }

    fun add(field: Field) {
        allFields.add(field)
        fieldsBySid.put(field.sID, field)
        // fieldsBySid.put(field.getCar()+"."+field.getSID(),field);
    }

    fun clearAllFields() {
        for (i in allFields.indices) {
            val f = allFields.get(i)
            f.setValue(0.0)
        }
    }

    private val defaultAssetName: String
        get() {
            // note - we might ditch non-alt mode. I doubt if it's worth the effort for CanSee dongle only
            if (CarInfo.isZOE) {
                if (CanZeApplication.container.appState.altFieldsMode) {
                    return CarInfo.assetPrefix + "_FieldsAlt.csv"
                }
            }
            return CarInfo.assetPrefix + "_Fields.csv"
        }

    companion object {
        private const val FIELD_SID = 0 // to be stated in HEX, no leading 0x
        private const val FIELD_ID = 1 // to be stated in HEX, no leading 0x
        private const val FIELD_FROM = 2 // decimal
        private const val FIELD_TO = 3 // decimal
        private const val FIELD_RESOLUTION = 4 // double
        private const val FIELD_OFFSET = 5 // double
        private const val FIELD_DECIMALS = 6 // decimal
        private const val FIELD_UNIT = 7
        private const val FIELD_REQUEST_ID = 8 // to be stated in HEX, no leading 0x
        private const val FIELD_RESPONSE_ID = 9 // to be stated in HEX, no leading 0x
        private const val FIELD_OPTIONS = 10 // to be stated in HEX, no leading 0x
        private const val FIELD_NAME = 11 // can be displayed/saved. Now only used for Diag ISO-TP
        private const val FIELD_LIST = 12 // same

        private var holder: Fields? = null

        @JvmStatic
        val instance: Fields
            get() = holder ?: Fields().also { holder = it }
        private var start = Calendar.getInstance().timeInMillis
    }
}
