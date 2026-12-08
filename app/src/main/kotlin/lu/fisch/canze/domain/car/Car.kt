package lu.fisch.canze.domain.car

/** The car model chosen in the settings; it selects field definitions and screen layouts. */
enum class Car {
    NONE,
    TWINGO,
    TWIZY,
    ZOE_Q210,
    ZOE_R240,
    ZOE_Q90,
    ZOE_R90,

    /** ZOE phase 2 (ZE50). */
    ZOE_PH2,
    SPRING,
    ;

    /** ZOE phase 1 (Q210, R240, Q90, R90/R110). */
    val isZoePh1: Boolean
        get() = this == ZOE_Q210 || this == ZOE_R240 || this == ZOE_Q90 || this == ZOE_R90
}
