package lu.fisch.canze.data.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.range.RangeLossStore

/** [RangeLossStore] in the app settings under "loss", as `RangeActivity` kept it. */
class SharedPreferencesRangeLossStore(private val settings: () -> SharedPreferences, private val logger: Logger) : RangeLossStore {
    override fun load(): Int {
        val percent = settings().getInt(KEY, DEFAULT_PERCENT)
        logger.d("LOSS (load): " + percent / PERCENT)
        return percent
    }

    override fun save(percent: Int) {
        settings().edit { putInt(KEY, percent) }
        logger.d("LOSS (save): " + percent / PERCENT)
    }

    private companion object {
        const val KEY = "loss"
        const val DEFAULT_PERCENT = 10
        const val PERCENT = 100.0
    }
}
