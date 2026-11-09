package lu.fisch.canze.data.settings

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import lu.fisch.canze.domain.settings.SettingKey

/*
 * [SettingKey]s on DataStore [Preferences]. A Preferences key equals any other key of the same
 * name, whatever its type, so lookups go by name and return the value as stored (old versions
 * stored some settings with other types; the SharedPreferences migration keeps them).
 */

/** The value stored under [name], of whatever type; null when nothing is stored. */
internal fun Preferences.setting(name: String): Any? = asMap()[stringPreferencesKey(name)]

/** Stores [value] under [key], replacing a value of another type. */
internal fun <T : Any> MutablePreferences.putSetting(key: SettingKey<T>, value: T) {
    removeSetting(key.name)
    when (key) {
        is SettingKey.Text -> this[stringPreferencesKey(key.name)] = value as String
        is SettingKey.Flag -> this[booleanPreferencesKey(key.name)] = value as Boolean
        is SettingKey.Number -> this[intPreferencesKey(key.name)] = value as Int
        is SettingKey.Decimal -> this[floatPreferencesKey(key.name)] = value as Float
        is SettingKey.TextSet -> this[stringSetPreferencesKey(key.name)] = (value as Set<*>).filterIsInstance<String>().toSet()
    }
}

internal fun MutablePreferences.removeSetting(name: String) {
    this -= stringPreferencesKey(name)
}
