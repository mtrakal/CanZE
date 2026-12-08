package lu.fisch.canze.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import lu.fisch.canze.domain.logging.NoOpLogger

/** Test double: a Preferences [DataStore] in memory. */
class InMemoryDataStore(initial: Preferences = mutablePreferencesOf()) : DataStore<Preferences> {
    private val state = MutableStateFlow(initial)
    private val mutex = Mutex()

    override val data: StateFlow<Preferences> = state

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = mutex.withLock {
        transform(state.value).also { state.value = it }
    }
}

/** [values] (name to String, Int, Boolean, Float or Set<String>) as stored [Preferences]. */
fun preferencesOf(values: Map<String, Any>): Preferences {
    val preferences = mutablePreferencesOf()
    for ((name, value) in values) {
        when (value) {
            is String -> preferences[stringPreferencesKey(name)] = value
            is Int -> preferences[intPreferencesKey(name)] = value
            is Boolean -> preferences[booleanPreferencesKey(name)] = value
            is Float -> preferences[floatPreferencesKey(name)] = value
            is Set<*> -> preferences[stringSetPreferencesKey(name)] = value.filterIsInstance<String>().toSet()
            else -> error("unsupported type of $name")
        }
    }
    return preferences.toPreferences()
}

/** A [DataStoreSettingsRepository] with [values] stored; it writes to [dataStore] at once (unconfined). */
fun inMemorySettings(values: Map<String, Any> = emptyMap(), dataStore: InMemoryDataStore = InMemoryDataStore(preferencesOf(values))) =
    DataStoreSettingsRepository(dataStore, dataStore.data.value, CoroutineScope(UnconfinedTestDispatcher()), NoOpLogger)
