package lu.fisch.canze.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import lu.fisch.canze.domain.car.CarInfo
import lu.fisch.canze.domain.driving.TripStart
import lu.fisch.canze.domain.driving.eco.EcoThresholds
import lu.fisch.canze.domain.home.HomeTab
import lu.fisch.canze.domain.logging.Logger
import lu.fisch.canze.domain.messages.MessageLevel
import lu.fisch.canze.domain.settings.AppSettings
import lu.fisch.canze.domain.settings.SettingKey
import lu.fisch.canze.domain.settings.SettingKeys
import lu.fisch.canze.domain.settings.SettingsEditor
import lu.fisch.canze.domain.settings.SettingsRepository
import lu.fisch.canze.domain.settings.ThemeMode
import lu.fisch.canze.domain.settings.UiStyle

/**
 * [SettingsRepository] over a Preferences [DataStore]; [create] makes the app's one, migrated from
 * the SharedPreferences file `lu.fisch.canze.settings` (key names and value types stay as they were).
 *
 * **Synchronous snapshot.** The poller, the settings load and the old activities read
 * settings synchronously, so the repository keeps the latest [Preferences] in memory:
 * - filled once from [initial], the result of a blocking first read of the DataStore when the
 *   repository is created (on first use of `AppContainer.settingsRepository`, at app start); that
 *   read also runs the migrations;
 * - changed by [edit] at once, so every reader (on any thread) sees a change right away, like
 *   `SharedPreferences.apply`;
 * - written to the DataStore in the background on [scope], one edit after the other in the order
 *   they were made. A failed write is logged; the snapshot keeps the value for this run.
 *
 * This repository is the only writer of the file, so the snapshot is not refreshed from
 * `DataStore.data`. Compose screens observe [settings], which follows the snapshot.
 */
class DataStoreSettingsRepository(private val dataStore: DataStore<Preferences>, initial: Preferences, scope: CoroutineScope, private val logger: Logger) :
    SettingsRepository {

    private val snapshot = MutableStateFlow(initial)
    private val lock = Any()

    /** The edits not yet written, in order. */
    private val pending = Channel<List<Change>>(Channel.UNLIMITED)

    init {
        scope.launch {
            for (changes in pending) {
                try {
                    dataStore.edit { preferences -> changes.forEach { it.applyTo(preferences) } }
                } catch (e: IOException) {
                    logger.e("Settings could not be written", e)
                }
            }
        }
    }

    override fun <T : Any> get(key: SettingKey<T>): T? = key.cast(raw(key))

    private fun raw(key: SettingKey<*>): Any? = snapshot.value.setting(key.name)

    override fun edit(block: SettingsEditor.() -> Unit) {
        val changes = RecordingEditor().apply(block).changes
        if (changes.isEmpty()) return
        synchronized(lock) {
            val next = snapshot.value.toMutablePreferences()
            changes.forEach { it.applyTo(next) }
            snapshot.value = next.toPreferences()
            pending.trySend(changes)
        }
    }

    override val settings: Flow<AppSettings> = snapshot.map { it.toAppSettings() }.distinctUntilChanged()

    override fun load(): AppSettings = snapshot.value.toAppSettings()

    /** The values and defaults of the settings load. */
    private fun Preferences.toAppSettings(): AppSettings {
        fun <T : Any> value(key: SettingKey<T>): T? = key.cast(setting(key.name))
        return AppSettings(
            deviceName = value(SettingKeys.deviceName),
            deviceAddress = value(SettingKeys.deviceAddress),
            httpGatewayUrl = value(SettingKeys.httpGateway),
            deviceType = value(SettingKeys.deviceType) ?: NO_DEVICE_TYPE,
            safeDrivingMode = value(SettingKeys.safeDrivingMode) ?: true,
            backgroundMode = value(SettingKeys.backgroundMode) ?: false,
            milesMode = value(SettingKeys.useMiles) ?: false,
            altFieldsMode = value(SettingKeys.useIsotpFields) ?: false,
            debugLog = value(SettingKeys.debugLog) ?: SettingKeys.logsOnByDefault,
            fieldLog = value(SettingKeys.fieldLog) ?: SettingKeys.logsOnByDefault,
            toastLevel = MessageLevel.fromValue(value(SettingKeys.toastLevel)) ?: MessageLevel.DEFAULT,
            car = value(SettingKeys.carModel) ?: CarInfo.CAR_NONE.toInt(),
        )
    }

    override var appVersion: String
        get() = get(SettingKeys.appVersion).orEmpty()
        set(value) = edit { this[SettingKeys.appVersion] = value }

    override var disclaimerSeen: Boolean
        get() = get(SettingKeys.disclaimerSeen) ?: false
        set(value) = edit { this[SettingKeys.disclaimerSeen] = value }

    override val themeMode: ThemeMode
        get() = ThemeMode.fromKey(get(SettingKeys.themeMode)) ?: ThemeMode.DEFAULT

    override val uiStyle: UiStyle
        get() = UiStyle.fromKey(get(SettingKeys.uiStyle)) ?: UiStyle.DEFAULT

    override val startupTab: HomeTab?
        get() = HomeTab.fromKey(get(SettingKeys.startupTab))

    override val startupScreen: String?
        get() = get(SettingKeys.startupScreen)?.takeIf { it.isNotEmpty() }

    /** As `DrivingActivity.getDestOdo`: old versions stored an integer. */
    override var destinationOdometer: Float
        get() = when (val stored = raw(SettingKeys.destinationOdometer)) {
            is Float -> stored
            is Int -> stored.toFloat()
            else -> 0f
        }
        set(value) = edit { this[SettingKeys.destinationOdometer] = value }

    /** As `DrivingActivity.getSavedTripStart`: a value of the wrong type keeps the defaults from there on. */
    override var tripStart: TripStart
        get() {
            var start = TripStart()
            val savedTripStart = decimalOrNull(SettingKeys.savedTripStart) ?: return start
            start = start.copy(savedTripStart = savedTripStart)
            val startDistance = decimalOrNull(SettingKeys.startDistance) ?: return start
            start = start.copy(startDistance = startDistance)
            val startEnergy = decimalOrNull(SettingKeys.startEnergy) ?: return start
            return start.copy(startEnergy = startEnergy)
        }
        set(value) = edit {
            this[SettingKeys.savedTripStart] = value.savedTripStart
            this[SettingKeys.startDistance] = value.startDistance
            this[SettingKeys.startEnergy] = value.startEnergy
        }

    override val ecoThresholds: EcoThresholds
        get() {
            val defaults = EcoThresholds.DEFAULT
            return EcoThresholds(
                ecoLimitKw = get(SettingKeys.ecoLimitKw) ?: defaults.ecoLimitKw,
                highLimitKw = get(SettingKeys.highLimitKw) ?: defaults.highLimitKw,
            ).coerced()
        }

    override var hudMirror: Boolean
        get() = get(SettingKeys.hudMirror) ?: false
        set(value) = edit { this[SettingKeys.hudMirror] = value }

    /** `getFloat(key, 0f)`: 0 when not stored, null (the old ClassCastException) for another type. */
    private fun decimalOrNull(key: SettingKey.Decimal): Float? {
        val stored = raw(key) ?: return 0f
        return key.cast(stored)
    }

    /** One change of an edit, applied to the snapshot and later to the file. */
    private sealed interface Change {
        fun applyTo(preferences: MutablePreferences)

        class Put<T : Any>(val key: SettingKey<T>, val value: T) : Change {
            override fun applyTo(preferences: MutablePreferences) = preferences.putSetting(key, value)
        }

        class Remove(val name: String) : Change {
            override fun applyTo(preferences: MutablePreferences) = preferences.removeSetting(name)
        }

        data object Clear : Change {
            override fun applyTo(preferences: MutablePreferences) = preferences.clear()
        }
    }

    private class RecordingEditor : SettingsEditor {
        val changes = mutableListOf<Change>()

        override fun <T : Any> set(key: SettingKey<T>, value: T) {
            changes += Change.Put(key, value)
        }

        override fun remove(key: SettingKey<*>) {
            changes += Change.Remove(key.name)
        }

        override fun clear() {
            changes += Change.Clear
        }
    }

    companion object {
        /** The name of the settings file (SharedPreferences before, now the DataStore file). */
        const val FILE = "lu.fisch.canze.settings"

        /** The settings load read the device type with this default. */
        private const val NO_DEVICE_TYPE = "Arduino"

        /**
         * The app's repository: DataStore file [FILE], migrated from the SharedPreferences file
         * [FILE] (all keys; the migration deletes them there) and from the keys of very old
         * versions. Blocks for the first read.
         */
        fun create(
            context: Context,
            logger: Logger,
            scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        ): DataStoreSettingsRepository {
            val appContext = context.applicationContext
            val dataStore = PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                migrations = listOf(
                    SharedPreferencesMigration(appContext, FILE),
                    OldSettingsMigration(logger),
                    ScreenKeysMigration { appContext.getString(it).uppercase(Locale.getDefault()) },
                    ThemeModeMigration(),
                ),
                scope = scope,
                produceFile = { appContext.preferencesDataStoreFile(FILE) },
            )
            return DataStoreSettingsRepository(dataStore, firstRead(dataStore, logger), scope, logger)
        }

        /** The blocking first read (runs the migrations); empty settings when the file cannot be read. */
        fun firstRead(dataStore: DataStore<Preferences>, logger: Logger): Preferences = try {
            runBlocking { dataStore.data.first() }
        } catch (e: IOException) {
            logger.e("Settings could not be read", e)
            emptyPreferences()
        }
    }
}
