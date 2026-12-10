package lu.fisch.canze.ui.speedcontrol

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lu.fisch.canze.R
import lu.fisch.canze.domain.speedcontrol.AverageSpeedMeter
import lu.fisch.canze.domain.speedcontrol.ObserveSpeedcontrolUseCase
import lu.fisch.canze.domain.speedcontrol.SpeedcontrolEvent
import lu.fisch.canze.ui.mvi.MviViewModel

/** The line under the log: a status message or the measurement details. */
@Immutable
sealed interface SpeedDetails {
    data class Text(val text: String) : SpeedDetails

    data class Message(@param:StringRes val id: Int) : SpeedDetails
}

/** Everything the average speed screen draws; the defaults are the layout's texts. */
@Immutable
data class SpeedcontrolState(
    val speed: String = DASH,
    /** The unit under the speed; null: the layout's "Tap anywhere to start". */
    val unit: String? = null,
    val log: String = "",
    val details: SpeedDetails = SpeedDetails.Text(""),
) {
    companion object {
        const val DASH = "-"
        const val WAITING = "..."
    }
}

sealed interface SpeedcontrolIntent {
    /** The screen was tapped: (re)start the measurement, log the last speed. */
    data object Start : SpeedcontrolIntent
}

sealed interface SpeedcontrolEffect

/** The texts `SpeedcontrolActivity` took from the resources (units with their leading space, date format). */
@Immutable
data class SpeedcontrolTexts(val km: String, val mi: String, val kmh: String, val mih: String, val dateFormat: String)

/**
 * `SpeedcontrolActivity`. [showDetails]: the measurement details line (`BuildConfig.BRANCH` is not
 * "master"), [sdk] is shown in it; [now] is the clock.
 */
class SpeedcontrolViewModel(
    observeSpeedcontrol: ObserveSpeedcontrolUseCase,
    private val milesMode: Boolean,
    private val texts: SpeedcontrolTexts,
    private val showDetails: Boolean,
    private val sdk: Int,
    private val now: () -> Long = System::currentTimeMillis,
) : MviViewModel<SpeedcontrolState, SpeedcontrolIntent, SpeedcontrolEffect>() {

    private val meter = AverageSpeedMeter()
    private val local = MutableStateFlow(SpeedcontrolState())

    override val state: StateFlow<SpeedcontrolState> = channelFlow {
        launch { observeSpeedcontrol().collect(::onEvent) }
        local.collect { send(it) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), local.value)

    private val distanceUnit get() = if (milesMode) texts.mi else texts.km
    private val speedUnit get() = if (milesMode) texts.mih else texts.kmh

    override fun onIntent(intent: SpeedcontrolIntent) {
        when (intent) {
            SpeedcontrolIntent.Start -> {
                meter.start()
                local.update { state ->
                    val speedNow = state.speed
                    val log = if (speedNow != SpeedcontrolState.DASH && speedNow != SpeedcontrolState.WAITING) {
                        SimpleDateFormat(texts.dateFormat, Locale.getDefault()).format(Date(now())) + ": " + speedNow + speedUnit + "\n" + state.log
                    } else {
                        state.log
                    }
                    state.copy(speed = SpeedcontrolState.WAITING, unit = speedUnit, log = log)
                }
            }
        }
    }

    private fun onEvent(event: SpeedcontrolEvent) {
        when (event) {
            is SpeedcontrolEvent.Speed -> meter.onSpeed(event.speed)

            is SpeedcontrolEvent.TripMeter -> {
                val update = meter.onTripMeter(event.distance, now()) ?: return
                local.update { state ->
                    when (update) {
                        AverageSpeedMeter.Update.GotFirst -> state.copy(details = SpeedDetails.Message(R.string.message_gotfirst))

                        AverageSpeedMeter.Update.GotSecond -> state.copy(details = SpeedDetails.Message(R.string.message_gotsecond))

                        AverageSpeedMeter.Update.WaitSecond -> state.copy(details = SpeedDetails.Message(R.string.message_waitsecond))

                        is AverageSpeedMeter.Update.Measuring -> state.copy(
                            speed = update.averageSpeed?.let { String.format(Locale.getDefault(), SPEED_FORMAT, it) } ?: state.speed,
                            details = SpeedDetails.Text(if (showDetails) detailsText(update) else ""),
                        )
                    }
                }
            }
        }
    }

    private fun detailsText(update: AverageSpeedMeter.Update.Measuring): String = String.format(
        Locale.getDefault(),
        "Distance:%.2f%s - Time:%s > %s = %s - Speed:%.2f%s - SpeedCalc:%.2f%s - SDK:%s",
        update.distance, distanceUnit,
        timeToStr(update.timeStart), timeToStr(update.timeEnd), timeToStr(update.timeEnd - update.timeStart),
        update.speed, speedUnit,
        update.speedCalc, speedUnit,
        sdk,
    )

    companion object {
        /** Whole numbers, less jumpy. */
        const val SPEED_FORMAT = "%.0f"

        /** As `SpeedcontrolActivity.timeToStr`: ms as hh:mm:ss (hours not wrapped). */
        fun timeToStr(ms: Long): String {
            val time = ms / MS_PER_SECOND
            val h = time / SECONDS_PER_HOUR
            val m = (time % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
            val s = time % SECONDS_PER_MINUTE
            return twoDigits(h) + ":" + twoDigits(m) + ":" + twoDigits(s)
        }

        /** A leading 0 below 10, as `timeToStr` did (more digits stay). */
        private fun twoDigits(value: Long) = (if (value < TEN) "0" else "") + value

        private const val MS_PER_SECOND = 1000
        private const val SECONDS_PER_HOUR = 3600
        private const val SECONDS_PER_MINUTE = 60
        private const val TEN = 10
    }
}
