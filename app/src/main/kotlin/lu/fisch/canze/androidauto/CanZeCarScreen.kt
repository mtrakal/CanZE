/*
    CanZE
    Take a closer look at your ZE car

    Copyright (C) 2015 - The CanZE Team
    http://canze.fisch.lu

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or any
    later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/
package lu.fisch.canze.androidauto

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlin.concurrent.Volatile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import lu.fisch.canze.CanZeApplication
import lu.fisch.canze.R

/**
 * The CanZE screen of Android Auto (plan 3): one of the three dashboards (Driving, Battery,
 * Charging) as a pane, the other two as its actions; a welcome list until the dongle is connected,
 * data arrived or the demo runs. A new template only when the shown content changed. The screen connects the dongle
 * itself ([AaConnection]): nothing is to be done on the phone while driving.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CanZeCarScreen(
    carContext: CarContext,
    private val source: AaDashboardSource = defaultSource(),
    connected: Flow<Boolean> = CanZeApplication.container.connectionManager.state.map { CanZeApplication.container.device?.isConnected == true },
    private val demo: () -> Boolean = { CanZeApplication.container.appState.demoMode },
    private val connection: AaConnection = AaConnection(carContext),
) : Screen(carContext) {

    private val panel = MutableStateFlow(AaPanel.DRIVING)
    private var pane: AaPane? = null
    private var isConnected = false
    private var lastShown: Shown? = null
    private var configured = true

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                startedScreens++
                configured = connection.configured()
                connection.connect()
            }

            override fun onStop(owner: LifecycleOwner) {
                startedScreens--
            }

            override fun onDestroy(owner: LifecycleOwner) {
                source.clear()
                connection.end()
            }
        })
        lifecycleScope.launch {
            // only the shown dashboard polls its fields
            panel.flatMapLatest { source.pane(it) }.collect { shown ->
                pane = shown
                invalidateIfChanged()
            }
        }
        lifecycleScope.launch {
            connected.collect {
                isConnected = it
                invalidateIfChanged()
            }
        }
    }

    override fun onGetTemplate(): Template {
        val shown = pane?.takeIf { isConnected || demo() || hasValues(it) }
        return if (shown == null) welcome() else paneTemplate(shown)
    }

    /** The rows the host allows (about four while driving), the other dashboards as actions. */
    private fun paneTemplate(shown: AaPane): Template {
        val pane = Pane.Builder()
        shown.rows.take(maxRows()).forEach { row ->
            pane.addRow(Row.Builder().setTitle(row.title).addText(carContext.getString(row.text)).build())
        }
        shown.image?.takeIf { apiLevel() >= IMAGE_API_LEVEL }?.let { image ->
            val bitmap = AaImageRenderer.render(image, carContext.isDarkMode)
            pane.setImage(CarIcon.Builder(IconCompat.createWithBitmap(bitmap)).build())
        }
        AaPanel.entries.filter { it != panel.value }.forEach { other ->
            pane.addAction(Action.Builder().setTitle(carContext.getString(titleOf(other))).setOnClickListener { show(other) }.build())
        }
        val title = title(carContext.getString(shown.title))
        val template = PaneTemplate.Builder(pane.build())
        return if (apiLevel() >= HEADER_API_LEVEL) template.setHeader(header(title)).build() else template.legacyHeader(title).build()
    }

    /** No dongle, no data, no demo: the connection state, connect again, the demo. Nothing asks for the phone. */
    private fun welcome(): Template {
        val list = ItemList.Builder()
        welcomeRows(configured).forEach { item ->
            val row = row(item.title, item.text)
            list.addItem(
                when (item) {
                    WelcomeRow.STATUS_CONNECTING, WelcomeRow.STATUS_NO_DONGLE -> row.build()
                    WelcomeRow.CONNECT_AGAIN -> row.setOnClickListener { connection.connect() }.build()
                    WelcomeRow.DEMO -> row.setOnClickListener { connection.startDemo() }.build()
                },
            )
        }
        val title = title(carContext.getString(R.string.app_name))
        val template = ListTemplate.Builder().setSingleList(list.build())
        return if (apiLevel() >= HEADER_API_LEVEL) template.setHeader(header(title)).build() else template.legacyHeader(title).build()
    }

    /** The title with the app icon (car API level 7+). */
    private fun header(title: String): Header = Header.Builder().setTitle(title).setStartHeaderAction(Action.APP_ICON).build()

    private fun row(title: Int, text: Int): Row.Builder = Row.Builder().setTitle(carContext.getString(title)).addText(carContext.getString(text))

    private fun title(text: String): String = if (demo()) text + " " + carContext.getString(R.string.aa_demo_badge) else text

    private fun show(other: AaPanel) {
        panel.value = other
        invalidateIfChanged()
    }

    /** The pane rows of the host (car API 2+), else the four rows most hosts show while driving (also before the level is known). */
    private fun maxRows(): Int = if (apiLevel() >= 2) {
        carContext.getCarService(ConstraintManager::class.java).getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_PANE)
    } else {
        DEFAULT_ROWS
    }

    /** The car API level of the host; 1 before it is known. */
    private fun apiLevel(): Int = runCatching { carContext.carAppApiLevel }.getOrDefault(1)

    /** Redraw only on a change: the host limits how often templates may be updated. */
    private fun invalidateIfChanged() {
        val shown = Shown(isConnected, demo(), panel.value, pane)
        if (shown != lastShown) {
            lastShown = shown
            invalidate()
        }
    }

    /** What the template depends on. */
    private data class Shown(val connected: Boolean, val demo: Boolean, val panel: AaPanel, val pane: AaPane?)

    companion object {
        private const val DEFAULT_ROWS = 4

        /** `Pane.setImage` needs car API 4. */
        private const val IMAGE_API_LEVEL = 4

        /** Header (title and header action) needs car API level 7. */
        private const val HEADER_API_LEVEL = 7

        // number of started car screens: while > 0 the phone keeps the dongle connected in the background
        @Volatile
        private var startedScreens = 0

        /** True while Android Auto shows CanZE, so the connection must survive the phone activity going to the background. */
        @JvmStatic
        val isActive: Boolean
            get() = startedScreens > 0

        /** The rows of the welcome list: with a chosen dongle it is connecting (and can be tried again), the demo always. */
        internal fun welcomeRows(configured: Boolean): List<WelcomeRow> = if (configured) {
            listOf(WelcomeRow.STATUS_CONNECTING, WelcomeRow.CONNECT_AGAIN, WelcomeRow.DEMO)
        } else {
            listOf(WelcomeRow.STATUS_NO_DONGLE, WelcomeRow.DEMO)
        }

        /** A pane with at least one value (a dongle may send without the connection state knowing yet). */
        internal fun hasValues(pane: AaPane): Boolean = pane.rows.any { it.title != "-" }

        internal fun titleOf(panel: AaPanel): Int = when (panel) {
            AaPanel.DRIVING -> R.string.button_Driving
            AaPanel.BATTERY -> R.string.button_Battery
            AaPanel.CHARGING -> R.string.button_Charging
        }

        private fun defaultSource(): AaDashboardSource {
            val container = CanZeApplication.container
            return AaDashboardSource(container.obdRepository, container.settingsRepository, container.currentCar, container.milesMode())
        }
    }
}

/** A row of the welcome list of the car screen. */
internal enum class WelcomeRow(val title: Int, val text: Int) {
    STATUS_CONNECTING(R.string.aa_connection_status_title, R.string.aa_connection_status_connecting),
    STATUS_NO_DONGLE(R.string.aa_connection_status_title, R.string.aa_connection_status_no_dongle),
    CONNECT_AGAIN(R.string.aa_connect_again_title, R.string.aa_connect_again_text),
    DEMO(R.string.aa_demo_title, R.string.aa_demo_text),
}
