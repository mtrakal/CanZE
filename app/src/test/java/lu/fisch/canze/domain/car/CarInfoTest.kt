package lu.fisch.canze.domain.car

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import lu.fisch.canze.CanZeApplication

class CarInfoTest :
    ShouldSpec({
        val state = CanZeApplication.container.appState

        fun withCar(code: Short, check: () -> Unit) {
            val saved = state.car
            try {
                state.car = code.toInt()
                check()
            } finally {
                state.car = saved
            }
        }

        should("keep the car codes and constants unchanged") {
            CarInfo.CAR_NONE shouldBe 0x000.toShort()
            CarInfo.CAR_TWINGO shouldBe 0x001.toShort()
            CarInfo.CAR_ZOE_Q210 shouldBe 0x002.toShort()
            CarInfo.CAR_TWIZY shouldBe 0x008.toShort()
            CarInfo.CAR_X10PH2 shouldBe 0x010.toShort()
            CarInfo.CAR_ZOE_R240 shouldBe 0x020.toShort()
            CarInfo.CAR_ZOE_Q90 shouldBe 0x040.toShort()
            CarInfo.CAR_ZOE_R90 shouldBe 0x080.toShort()
            CarInfo.CAR_SPRING shouldBe 0x030.toShort()
            CarInfo.REDUCTION shouldBe 9.32
            CarInfo.POKE_SECURE_GATEWAY shouldBe false
        }

        should("select the ZOE Ph2 asset folder for CAR_X10PH2") {
            withCar(CarInfo.CAR_X10PH2) {
                CarInfo.isPh2 shouldBe true
                CarInfo.isSpring shouldBe false
                CarInfo.isZOE shouldBe false
                CarInfo.assetPrefix shouldBe "ZOE_Ph2/"
            }
        }

        should("recognise the Dacia Spring and its asset folder") {
            withCar(CarInfo.CAR_SPRING) {
                CarInfo.isSpring shouldBe true
                CarInfo.isPh2 shouldBe false
                CarInfo.assetPrefix shouldBe "Spring/"
            }
        }

        should("recognise the phase 1 ZOE models") {
            withCar(CarInfo.CAR_ZOE_R240) {
                CarInfo.isZOE shouldBe true
                CarInfo.assetPrefix shouldBe "ZOE/"
            }
            withCar(CarInfo.CAR_ZOE_Q210) { CarInfo.isZOE shouldBe true }
            withCar(CarInfo.CAR_ZOE_Q90) { CarInfo.isZOE shouldBe true }
            withCar(CarInfo.CAR_ZOE_R90) { CarInfo.isZOE shouldBe true }
        }

        should("select the Twingo and Twizy asset folders") {
            withCar(CarInfo.CAR_TWINGO) {
                CarInfo.isTwingo shouldBe true
                CarInfo.isTwizy shouldBe false
                CarInfo.assetPrefix shouldBe "Twingo_3_Ph2/"
            }
            withCar(CarInfo.CAR_TWIZY) {
                CarInfo.isTwizy shouldBe true
                CarInfo.isTwingo shouldBe false
                CarInfo.assetPrefix shouldBe "Twizy/"
            }
        }

        should("fall back to the ZOE folder without a car") {
            withCar(CarInfo.CAR_NONE) {
                CarInfo.car shouldBe 0
                CarInfo.isZOE shouldBe false
                CarInfo.isPh2 shouldBe false
                CarInfo.isSpring shouldBe false
                CarInfo.assetPrefix shouldBe "ZOE/"
            }
        }
    })
