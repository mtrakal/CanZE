package lu.fisch.canze.data.settings

import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.range.RangeLossStore
import lu.fisch.canze.domain.settings.SettingKeys
import lu.fisch.canze.domain.settings.SettingsRepository

/** [RangeLossStore] in the app settings under "loss", as `RangeActivity` kept it. */
class SettingsRangeLossStore(private val settings: () -> SettingsRepository, private val logger: Logger) : RangeLossStore {
    override fun load(): Int {
        val percent = settings()[SettingKeys.rangeLoss] ?: DEFAULT_PERCENT
        logger.d("LOSS (load): " + percent / PERCENT)
        return percent
    }

    override fun save(percent: Int) {
        settings().edit { this[SettingKeys.rangeLoss] = percent }
        logger.d("LOSS (save): " + percent / PERCENT)
    }

    private companion object {
        const val DEFAULT_PERCENT = 10
        const val PERCENT = 100.0
    }
}
