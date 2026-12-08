package lu.fisch.canze.domain.car

import lu.fisch.canze.CanZeApplication

/**
 * The car codes (`CAR_*`, stored in the option property of a field and in the `carModel` setting)
 * and the helpers that depend on the car chosen in the settings. The car is read from
 * `AppState.car` of the application container, so the helpers need no Activity.
 */
object CarInfo {
    // note that the CAR constants are stored in the option property of the field object
    // this is a short
    // public static final short CAR_MASK            = 0xff;
    const val CAR_NONE: Short = 0x000

    // public static final int CAR_ANY               = 0x0ff;
    const val CAR_TWINGO: Short = 0x001
    const val CAR_ZOE_Q210: Short = 0x002

    // public static final short CAR_KANGOO = 0x004;
    const val CAR_TWIZY: Short = 0x008
    const val CAR_X10PH2: Short = 0x010 // ZE50
    const val CAR_ZOE_R240: Short = 0x020
    const val CAR_ZOE_Q90: Short = 0x040
    const val CAR_ZOE_R90: Short = 0x080

    // Dacia Spring has its own asset folder whose fields are flagged ff/1ff/2ff/4ff, so the
    // bit overlap with CAR_X10PH2 | CAR_ZOE_R240 does not matter. Same value as CanZE+ uses.
    const val CAR_SPRING: Short = 0x030

    const val REDUCTION: Double = 9.32 // update suggested by Loc Dao

    const val POKE_SECURE_GATEWAY: Boolean = false

    /** The car code chosen in the settings (one of the `CAR_*` values). */
    @JvmStatic
    val car: Int
        get() = CanZeApplication.container.appState.car

    val isZOE: Boolean
        get() = (car == CAR_ZOE_Q90.toInt() || car == CAR_ZOE_Q210.toInt() || car == CAR_ZOE_R90.toInt() || car == CAR_ZOE_R240.toInt())

    val isPh2: Boolean
        get() = (car == CAR_X10PH2.toInt())

    @JvmStatic
    val isSpring: Boolean
        get() = (car == CAR_SPRING.toInt())

    val isTwingo: Boolean
        get() = (car == CAR_TWINGO.toInt())

    val isTwizy: Boolean
        get() = (car == CAR_TWIZY.toInt())

    @JvmStatic
    val assetPrefix: String
        get() {
            if (isPh2) return "ZOE_Ph2/"
            if (isTwingo) return "Twingo_3_Ph2/"
            if (isTwizy) return "Twizy/"
            if (isSpring) return "Spring/"
            return "ZOE/"
        }
}
