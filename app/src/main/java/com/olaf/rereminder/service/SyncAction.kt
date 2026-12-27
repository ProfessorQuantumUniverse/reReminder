package com.olaf.rereminder.service

import com.olaf.rereminder.data.Reminder
import com.olaf.rereminder.data.hasEnded

/*
 * The decisions [ReminderScheduler.sync] takes for each reminder, apart from the alarms
 * themselves. Pure, so the rules around a reminder's end are covered by plain unit tests.
 */

/** What [ReminderScheduler.sync] does with one reminder. */
internal enum class SyncAction {
    /** Running: arm its next alert. */
    ARM,

    /** Off because it ended, but its last alarm was snoozed: only that snooze stays armed. */
    KEEP_SNOOZE,

    /** Off, or everything is paused: no alarm at all. */
    CLEAR,
}

internal fun syncAction(reminder: Reminder, masterEnabled: Boolean, nowMillis: Long): SyncAction = when {
    masterEnabled && reminder.enabled -> SyncAction.ARM
    reminder.snoozeUntil > nowMillis && snoozeRings(reminder, masterEnabled, nowMillis) -> SyncAction.KEEP_SNOOZE
    else -> SyncAction.CLEAR
}

/**
 * Whether a snooze of [reminder] still rings at [nowMillis]: while the reminder is on, and also
 * once it has ended — the alarm that was snoozed was then its last one. Switching a reminder off,
 * or pausing everything, drops it.
 */
internal fun snoozeRings(reminder: Reminder, masterEnabled: Boolean, nowMillis: Long): Boolean =
    masterEnabled && (reminder.enabled || reminder.hasEnded(nowMillis))

/**
 * A reminder just armed that has nothing left before its end switches itself off. It stays in
 * the list, and goes back on once its end is moved.
 */
internal fun Reminder.offOnceEnded(nowMillis: Long): Reminder =
    if (nextTriggerAt == 0L && hasEnded(nowMillis)) copy(enabled = false) else this
