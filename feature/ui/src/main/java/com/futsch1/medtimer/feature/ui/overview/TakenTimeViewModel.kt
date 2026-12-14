package com.futsch1.medtimer.feature.ui.overview

import androidx.lifecycle.ViewModel
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.ui.TimeFormatter
import com.futsch1.medtimer.feature.ui.overview.actions.TakenTimeRequest
import com.futsch1.medtimer.feature.ui.overview.actions.takenTimeOrNull
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject

/**
 * The Taken at picker in progress. [date] and [time] are in effect, [dateText] is [date] as the time picker title
 * shows it, and [today] is the last day the date picker offers. [revision] changes with every step, so the UI opens
 * a fresh picker on [time] even when the values repeat.
 */
data class TakenTimePickerState(
    val request: TakenTimeRequest,
    val step: Step,
    val date: LocalDate,
    val dateText: String,
    val time: LocalTime,
    val today: LocalDate,
    val isRetry: Boolean,
    val revision: Int,
) {
    enum class Step { TIME, DATE }
}

/** A confirmed Taken at: the doses of [request] are taken at [takenTime]. */
class TakenTimeConfirmation(val request: TakenTimeRequest, val takenTime: Instant)

/**
 * Asks for the time a dose was really taken, and holds the picker state, so the pickers survive configuration
 * changes. Only a time picker opens, on the current date and time. Its Change date button opens a date picker on
 * the date in effect, with later days disabled. Date OK makes the picked day the date in effect, date Cancel keeps
 * it; both return to the time picker with the clock kept. Only time picker OK confirms. A time in the future is
 * rejected and the time picker opens again on the current time with a hint, because a future taken time would
 * shift the next due time of interval and linked reminders.
 */
@HiltViewModel
class TakenTimeViewModel @Inject constructor(
    private val timeAccess: TimeAccess,
    private val timeFormatter: TimeFormatter,
) : ViewModel() {
    private val _state = MutableStateFlow<TakenTimePickerState?>(null)
    val state: StateFlow<TakenTimePickerState?> = _state.asStateFlow()

    private val _confirmations = Channel<TakenTimeConfirmation>(Channel.BUFFERED)

    /** Each confirmed time, once; the UI takes the doses. */
    val confirmations: Flow<TakenTimeConfirmation> = _confirmations.receiveAsFlow()

    fun request(request: TakenTimeRequest) {
        val now = now()
        _state.value = TakenTimePickerState(
            request = request,
            step = TakenTimePickerState.Step.TIME,
            date = now.toLocalDate(),
            dateText = timeFormatter.localDateToString(now.toLocalDate()),
            time = now.toLocalTime(),
            today = now.toLocalDate(),
            isRetry = false,
            revision = 0,
        )
    }

    /** Change date on the time picker; [time] is the clock as the user left it. */
    fun changeDate(time: LocalTime) = update { copy(step = TakenTimePickerState.Step.DATE, time = time, today = now().toLocalDate()) }

    fun confirmDate(date: LocalDate) = update {
        copy(step = TakenTimePickerState.Step.TIME, date = date, dateText = timeFormatter.localDateToString(date), isRetry = false)
    }

    /** Cancel, back or outside tap on the date picker: back to the time picker on the date in effect, with the clock kept. */
    fun cancelDate() = update { copy(step = TakenTimePickerState.Step.TIME, isRetry = false) }

    fun confirmTime(time: LocalTime) {
        val current = _state.value ?: return
        val zone = timeAccess.systemZone()
        val takenTime = takenTimeOrNull(current.date, time, zone, timeAccess.now())
        if (takenTime != null) {
            _state.value = null
            _confirmations.trySend(TakenTimeConfirmation(current.request, takenTime))
        } else {
            // A future date cannot hold a valid time, so the retry moves to today.
            val now = now()
            val date = minOf(current.date, now.toLocalDate())
            update {
                copy(date = date, dateText = timeFormatter.localDateToString(date), time = now.toLocalTime(), isRetry = true)
            }
        }
    }

    /** Back or outside tap on the time picker, which ends Taken at without taking anything. */
    fun cancel() {
        _state.value = null
    }

    private fun update(change: TakenTimePickerState.() -> TakenTimePickerState) {
        val current = _state.value ?: return
        _state.value = current.change().copy(revision = current.revision + 1)
    }

    private fun now(): LocalDateTime = timeAccess.now().atZone(timeAccess.systemZone()).toLocalDateTime()
}
