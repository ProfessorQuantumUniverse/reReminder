package com.olaf.rereminder.ui.editor

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.olaf.rereminder.data.EventsLeft
import com.olaf.rereminder.data.Reminder
import com.olaf.rereminder.data.ReminderRepository
import com.olaf.rereminder.data.Repeat
import com.olaf.rereminder.data.RepeatUnit
import com.olaf.rereminder.data.canSwitchOn
import com.olaf.rereminder.data.eventsLeftAfter
import com.olaf.rereminder.service.ReminderScheduler
import com.olaf.rereminder.ui.navigation.Routes
import com.olaf.rereminder.ui.theme.ReminderAccents
import com.olaf.rereminder.utils.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Holds the reminder being edited.
 *
 * The id arrives through [SavedStateHandle] — it is a navigation argument — so the draft is
 * already loaded by the time the screen first composes, and the editor never renders a frame of
 * a blank reminder before filling itself in.
 */
class ReminderEditorViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {

    private val repository = ReminderRepository.get(application)
    private val scheduler = ReminderScheduler(application)

    private val existing: Reminder? =
        savedStateHandle.get<Int>(Routes.ARG_ID)
            ?.takeIf { it > NEW_ID }
            ?.let { repository.get(it) }

    val isNew: Boolean = existing == null

    /** Opened because the user tried to switch on a reminder that has ended: its end comes into view. */
    val focusEnd: Boolean = savedStateHandle.get<Boolean>(Routes.ARG_FOCUS_END) ?: false

    /** The stored reminder has ended: it stays off until saved with a later end, which switches it back on. */
    val wasEnded: Boolean = existing?.let { !it.enabled && !it.canSwitchOn(System.currentTimeMillis()) } ?: false

    private val _draft = MutableStateFlow(
        existing ?: Reminder(
            id = NEW_ID,
            repeat = Repeat(RepeatUnit.TIME, DEFAULT_INTERVAL_MINUTES),
            // Give each new timer a different accent so the list stays easy to scan.
            colorIndex = repository.reminders.value.size % ReminderAccents.size,
        )
    )
    val draft: StateFlow<Reminder> = _draft.asStateFlow()

    /**
     * What the draft has left before its end, as it will run once saved; null without an end.
     * Counted off the main thread, and only again when the timing changes, not on every keystroke.
     */
    val eventsLeft: StateFlow<EventsLeft?> = _draft
        .distinctUntilChangedBy { listOf(it.repeat, it.windows, it.startAtMillis, it.endAtMillis) }
        .map { draft ->
            val now = System.currentTimeMillis()
            val stored = existing
            // A running reminder whose timing is untouched keeps its grid. Anything else starts
            // counting when it is saved or switched on, which is now as far as the count goes.
            val keepsGrid = stored != null && stored.enabled && !timingChanged(stored, draft)
            (if (keepsGrid) draft else draft.copy(anchorMillis = now)).eventsLeftAfter(now)
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    fun update(transform: (Reminder) -> Reminder) {
        _draft.value = transform(_draft.value)
    }

    /** Whether Save is offered. One whose end has passed is still saved, switched off, so nothing typed is lost. */
    fun canSave(draft: Reminder): Boolean = draft.isSchedulable

    /**
     * Set once the draft has been saved or deleted. The editor keeps taking taps while it animates
     * away, and a second tap on Save for a new timer would otherwise add it twice.
     */
    private var finished = false

    /** What [save] did. */
    enum class SaveResult {
        /** Nothing was saved, and the editor stays open. */
        NOT_SAVED,
        SAVED,
        /** Saved, but its end leaves it nothing to go off for, so it is (or went) off. */
        SAVED_ENDED,
    }

    /** Saves the draft. */
    fun save(): SaveResult {
        // The editor carries times of day through an interval while the user tries units out;
        // an interval saved with them would only look different from one without.
        val draft = _draft.value.withoutStrayTimes()
            .let { it.copy(earlyAlerts = it.earlyAlerts.filter { offset -> offset < it.repeat.shortestGapMinutes }) }
        val now = System.currentTimeMillis()
        if (finished || !draft.isSchedulable) return SaveResult.NOT_SAVED
        finished = true

        if (isNew) {
            // Created already ended: kept, but off, like any reminder that has ended.
            val ended = !draft.canSwitchOn(now)
            val created = repository.add(
                draft.copy(enabled = draft.enabled && !ended, anchorMillis = 0L, nextTriggerAt = 0L, nextEventAt = 0L)
            )
            scheduler.restart(created.id)
            return if (ended) SaveResult.SAVED_ENDED else SaveResult.SAVED
        }

        val before = existing!!
        // An ended reminder was only off because it ended: given a later end, it goes back on.
        val switchOn = wasEnded && draft.canSwitchOn(now)
        // Only what the editor shows comes from the draft; the scheduler's bookkeeping and the
        // list position stay as stored, in case they moved while the editor was open.
        repository.update(draft.id) { stored ->
            draft.copy(
                enabled = stored.enabled || switchOn,
                sortIndex = stored.sortIndex,
                anchorMillis = stored.anchorMillis,
                nextTriggerAt = stored.nextTriggerAt,
                nextEventAt = stored.nextEventAt,
                snoozeUntil = stored.snoozeUntil,
            )
        }
        // A new rhythm starts counting now, as does a reminder switched on; renaming a reminder
        // or moving its end must not reset its countdown.
        if (switchOn || timingChanged(before, draft)) scheduler.restart(draft.id) else scheduler.sync()
        // A running reminder given an end that has passed is switched off by the scheduler.
        val switchedOff = before.enabled && repository.get(draft.id)?.enabled == false
        return if (switchedOff) SaveResult.SAVED_ENDED else SaveResult.SAVED
    }

    fun delete() {
        val id = _draft.value.id
        if (finished || id <= NEW_ID) return
        finished = true

        scheduler.cancel(id)
        repository.delete(id)
        NotificationHelper.cancelReminderNotification(getApplication(), id)
    }

    private fun timingChanged(before: Reminder, after: Reminder): Boolean =
        before.repeat != after.repeat ||
            before.windows != after.windows ||
            before.startAtMillis != after.startAtMillis

    companion object {
        const val NEW_ID = 0
        private const val DEFAULT_INTERVAL_MINUTES = 30
        private const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
