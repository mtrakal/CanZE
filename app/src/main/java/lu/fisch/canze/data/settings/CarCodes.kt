package lu.fisch.canze.data.settings

import lu.fisch.canze.activities.MainActivity
import lu.fisch.canze.domain.car.Car

/** The [Car] for a stored car code (`MainActivity.CAR_*`, setting `carModel`). */
fun carFromCode(code: Int): Car = when (code) {
    MainActivity.CAR_TWINGO.toInt() -> Car.TWINGO
    MainActivity.CAR_TWIZY.toInt() -> Car.TWIZY
    MainActivity.CAR_ZOE_Q210.toInt() -> Car.ZOE_Q210
    MainActivity.CAR_ZOE_R240.toInt() -> Car.ZOE_R240
    MainActivity.CAR_ZOE_Q90.toInt() -> Car.ZOE_Q90
    MainActivity.CAR_ZOE_R90.toInt() -> Car.ZOE_R90
    MainActivity.CAR_X10PH2.toInt() -> Car.ZOE_PH2
    MainActivity.CAR_SPRING.toInt() -> Car.SPRING
    else -> Car.NONE
}
