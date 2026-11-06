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
package lu.fisch.canze.actors

/**
 * Battery
 * 
 * This class represents a mathematical representation of the battery and it's charging behavior.
 * Please note that this class has no relation with the real battery in the car. It is ONLY used
 * for prediction and it's SOC, or any parameter, or any calculation is an approximation. For non
 * predictive functions, always use the paramters as they are supplied by the car's LBC.
 * 
 */
class Battery {
    private var temperature = 10.0
    private var stateOfCharge = 11.0 // watch it: in kWh!!!
    private var chargerPower = 11.0 // in kW
    private var capacity = 22.0 // in kWh
    var maxDcPower: Double = 0.0 // in kW. This excludes the max imposed by the external charger
        private set
    private var dcPower = 0.0 // in kW This includes the max imposed by the external charger
    var timeRunning: Int = 0 // seconds in iteration, reset by setStateOfChargePerc

    @JvmField
    var dcPowerUpperLimit: Double = 40.0 // for R240/R90 use 20

    @JvmField
    var dcPowerLowerLimit: Double = 2.0 // for R240/R90 use 1
    private var rawCapacity = 22.0 // R90/Q90 use 41
    private val batteryType = 22 //
    private var cons = 0.0
    private var tempx = 0.0
    private var socy = 0.0
    private var tempxsocy = 0.0
    private var soh = 100.0

    private fun predictMaxDcPower() {
        // if the state of charge (in kW) exceeds the capacity of the battery

        if (stateOfCharge >= capacity) {
            // stop charging
            maxDcPower = 0.0

            // if there is capacity left to charge
        } else {
            // calculate the SOC in percantage
            val stateOfChargePercentage = stateOfCharge * 100.0 / capacity

            // get a rounded temperature
            val intTemperature = temperature.toInt()

            // now use a model to calculate the DC power, based on SOC and temperature
            maxDcPower = cons + (tempx * intTemperature) + (tempxsocy * stateOfChargePercentage * intTemperature) + (socy * stateOfChargePercentage)

            if (maxDcPower > dcPowerUpperLimit) {
                maxDcPower = dcPowerUpperLimit
            } else if (maxDcPower < dcPowerLowerLimit) {
                maxDcPower = dcPowerLowerLimit
            }
        }
    }

    private fun predictDcPower() {
        // calculate what the battery can take

        predictMaxDcPower()

        // predict the efficiency of the charger (assuming it will run at the cpacity the battery can take)
        var efficiency = 0.80 + maxDcPower * 0.00375

        // predict what is needed on the AC side to give thabattery what it can take
        val requestedAcPower = maxDcPower / efficiency

        // if this is more than what the charger can deliver
        if (requestedAcPower > chargerPower) {
            // recalculate the efficiency based on the maximum the charger can deliver

            efficiency = 0.80 + chargerPower * 0.00375

            // DC is maximum AC corrected for efficiency
            dcPower = chargerPower * efficiency

            // if this is less than the charger can delever
        } else {
            // DC is what the battery can take

            dcPower = maxDcPower
        }
    }

    /*
     * iteration is in effect numerical integration of the power function to the SOC, respecting temperature and energy efficiency effects
     */
    fun iterateCharging(seconds: Int) {
        this.timeRunning += seconds
        predictDcPower()
        setTemperature(temperature + (seconds * dcPower / 7200)) // assume one degree per 40 kW per 3 minutes (180 seconds)
        this.stateOfChargeKw = stateOfCharge + (dcPower * seconds * 0.95) / 3600 // 1kW adds 95% of 1kWh in 60 minutes
    }

    private fun adjustRawCapacity() {
        // adjust for capacity loss due to temperature differences (system wide)
        if (temperature > 15.0) { // above 15C: 100%
            capacity = rawCapacity
        } else if (temperature > 0) { // above 0C: 10% gradual decline over the 15C
            capacity = rawCapacity * (0.9 + temperature * 0.1 / 15.0)
        } else { // under 0C: 20% gradual decline per 15C
            capacity = rawCapacity * (0.9 + temperature * 0.2 / 15.0)
        }
        capacity = capacity * soh / 100.0
        // ensure the SOC is refreshed. This is only relevant for a very full battery
        this.stateOfChargeKw = this.stateOfChargeKw
    }


    fun setBatteryType(batteryType: Int) {
        when (batteryType) {
            22 -> {
                setRawCapacity(22.0)
                //setCoefficients (19.00,  3.600, -0.026, -0.34000);
                setCoefficients(19.00, 3.600, -0.340, -0.02600)
            }

            26 -> {
                setRawCapacity(26.0)
                setCoefficients(19.00, 3.600, -0.340, -0.02600)
            }

            41 -> {
                setCoefficients(14.93, 1.101, -0.145, -0.00824)
                setRawCapacity(41.0)
            }
        }
    }


    /*
     * Getters and setters
     */
    private fun setCoefficients(cons: Double, tempx: Double, socy: Double, tempxsocy: Double) {
        this.cons = cons
        this.tempx = tempx
        this.socy = socy
        this.tempxsocy = tempxsocy
    }

    fun getTemperature(): Double {
        return temperature
    }

    fun setTemperature(temperature: Double) {
        this.temperature = temperature
        adjustRawCapacity()
    }

    var stateOfChargeKw: Double
        get() = stateOfCharge
        set(stateOfCharge) {
            this.stateOfCharge = stateOfCharge
            if (this.stateOfCharge > this.capacity) this.stateOfCharge = this.capacity
        }

    var stateOfChargePerc: Double
        get() = stateOfCharge * 100 / this.capacity
        set(stateOfCharge) {
            this.stateOfChargeKw = stateOfCharge * this.capacity / 100
        }

    fun getChargerPower(): Double {
        return chargerPower
    }

    fun setChargerPower(chargerPower: Double) {
        this.chargerPower = chargerPower
        if (this.chargerPower > 43.0) {
            this.chargerPower = 43.0
        } else if (this.chargerPower < 1.84) {
            this.chargerPower = 1.84
        }
    }

    fun getDcPower(): Double {
        predictDcPower()
        return dcPower
    }

    fun getRawCapacity(): Double {
        return rawCapacity
    }

    fun setRawCapacity(rawCapacity: Double) {
        this.rawCapacity = rawCapacity
        adjustRawCapacity()
    }

    fun setStateOfHealth(soh: Double) {
        this.soh = soh
        adjustRawCapacity()
    }
}
