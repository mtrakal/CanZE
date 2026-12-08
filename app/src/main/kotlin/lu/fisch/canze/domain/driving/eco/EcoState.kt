package lu.fisch.canze.domain.driving.eco

/**
 * The colour band of the battery power on the driving screens, from regeneration to high consumption.
 * [NEUTRAL]: no usable power (none yet, or the data is gone); the screens show no tint.
 */
enum class EcoState { NEUTRAL, REGEN, ECO, NORMAL, HIGH }
