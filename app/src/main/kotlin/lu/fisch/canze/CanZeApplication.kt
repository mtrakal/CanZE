package lu.fisch.canze

import android.app.Application
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.IntentFilter
import lu.fisch.canze.data.logging.AndroidLogger
import lu.fisch.canze.data.settings.DataStoreSettingsRepository
import lu.fisch.canze.domain.logging.AppLog
import lu.fisch.canze.ui.main.BluetoothLossReceiver

/**
 * Creates the [AppContainer] and the logger before any activity, service or widget runs.
 */
class CanZeApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        AppLog.init(AndroidLogger())
        current = AppContainer(
            { scope -> DataStoreSettingsRepository.create(this, AppLog, scope) },
            appContext = this,
            systemBluetoothManager = getSystemService(BluetoothManager::class.java),
        )
        // a lost dongle, also while only Android Auto shows CanZE (no activity)
        registerReceiver(BluetoothLossReceiver { !container.activityBound }, IntentFilter(BluetoothDevice.ACTION_ACL_DISCONNECTED))
    }

    companion object {
        @Volatile
        private var current: AppContainer? = null

        /**
         * The container created in [onCreate]. Without an [Application] (JVM unit tests) a container
         * without settings is created on first use.
         */
        @JvmStatic
        val container: AppContainer
            get() = current ?: synchronized(this) {
                current ?: AppContainer({ error("No settings without CanZeApplication") }).also { current = it }
            }
    }
}
