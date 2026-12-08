package lu.fisch.canze.data.settings

import lu.fisch.canze.domain.car.Car
import lu.fisch.canze.domain.car.CarInfo

/** The [Car] for a stored car code (`CarInfo.CAR_*`, setting `carModel`). */
fun carFromCode(code: Int): Car = when (code) {
    CarInfo.CAR_TWINGO.toInt() -> Car.TWINGO
    CarInfo.CAR_TWIZY.toInt() -> Car.TWIZY
    CarInfo.CAR_ZOE_Q210.toInt() -> Car.ZOE_Q210
    CarInfo.CAR_ZOE_R240.toInt() -> Car.ZOE_R240
    CarInfo.CAR_ZOE_Q90.toInt() -> Car.ZOE_Q90
    CarInfo.CAR_ZOE_R90.toInt() -> Car.ZOE_R90
    CarInfo.CAR_X10PH2.toInt() -> Car.ZOE_PH2
    CarInfo.CAR_SPRING.toInt() -> Car.SPRING
    else -> Car.NONE
}
