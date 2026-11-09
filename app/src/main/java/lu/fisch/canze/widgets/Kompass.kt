package lu.fisch.canze.widgets

import lu.fisch.canze.interfaces.DrawSurfaceInterface

/**
 *
 * @author robertfisch
 */
class Kompass : Tacho {
    constructor() : super()

    constructor(x: Int, y: Int, width: Int, height: Int) : super(x, y, width, height)

    constructor(drawSurface: DrawSurfaceInterface?, x: Int, y: Int, width: Int, height: Int) : super(drawSurface, x, y, width, height)

    // the compass is symmetric around 0
    override var max: Int
        get() = super.max
        set(max) {
            super.max = max
            super.min = -max
        }

    override var min: Int
        get() = super.min
        set(min) {
            super.min = min
            super.max = -min
        }

    /* --------------------------------
     * Serialization
     \ ------------------------------ */
    override fun dataToJson(): String = ""

    override fun dataFromJson(json: String?) {
    }
}
