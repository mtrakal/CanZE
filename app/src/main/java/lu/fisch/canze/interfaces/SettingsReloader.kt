package lu.fisch.canze.interfaces

/** Reads the stored settings again and applies them (new device, car, modes). */
interface SettingsReloader {
    fun reloadSettings()
}
