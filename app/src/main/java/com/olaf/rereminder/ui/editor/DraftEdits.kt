package com.olaf.rereminder.ui.editor

import com.olaf.rereminder.data.Reminder
import com.olaf.rereminder.data.Repeat
import com.olaf.rereminder.data.TimeWindow
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/*
 * The edits the timing card makes to a draft. Pure — no Compose, no clock unless one is passed in —
 * so the rules that keep a draft consistent are covered by plain unit tests.
 *
 * A calendar repeat (days, weeks, months) is shown as two plain rows: the date it starts on and
 * the time or times of day it goes off at. As soon as the user touches either one, the draft keeps
 * its times in [Repeat.timesOfDay] and its start at the midnight of the start date, so the start
 * only says which day comes first and never hides one of that day's times.
 */

/** What a freshly added time of day starts out at, before the user moves the clock. */
internal const val DEFAULT_NEW_TIME_MINUTE = 12 * 60

/**
 * Applies a new repeat rule and keeps the rest of the reminder consistent with it: calendar
 * repeats need a start to count from, and early alerts must stay shorter than the gap between two
 * events.
 *
 * The repeat dialog only sets the unit and the dates, so the times of day are carried over — also
 * through an interval, where they do nothing, so trying "every 2 hours" and going back to "every
 * day" still finds 7:00 and 19:00. Saving drops them from an interval for good.
 */
internal fun Reminder.withRepeat(
    repeat: Repeat,
    nowMillis: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): Reminder {
    val next = repeat.copy(timesOfDay = this.repeat.timesOfDay)
    val start = when {
        next.isCalendar && !hasStartMoment -> nextFullHour(nowMillis, zone)
        // An interval counts from a moment, not a day: start it at the first of the times.
        !next.isCalendar && this.repeat.isCalendar && this.repeat.hasOwnTimes && hasStartMoment ->
            Reminder.startMomentOf(dateOf(startAtMillis, zone), this.repeat.activeTimes.first(), zone)

        else -> startAtMillis
    }
    return copy(
        repeat = next,
        startAtMillis = start,
        earlyAlerts = earlyAlerts.filter { it < next.shortestGapMinutes },
    )
}

/** Moves a calendar reminder to start on [date], keeping the times of day it goes off at. */
internal fun Reminder.withStartDate(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Reminder {
    val times = calendarTimes(zone).ifEmpty { listOf(DEFAULT_NEW_TIME_MINUTE) }
    return copy(startAtMillis = startOfDay(date, zone)).withTimes(times, zone)
}

/** Sets the time of day at [index] to [minuteOfDay], or adds it when [index] is not in the list. */
internal fun Reminder.withTime(
    index: Int,
    minuteOfDay: Int,
    zone: ZoneId = ZoneId.systemDefault(),
): Reminder {
    val times = calendarTimes(zone).toMutableList()
    if (index in times.indices) times[index] = minuteOfDay else times += minuteOfDay
    return withTimes(times, zone)
}

/** Removes the time of day at [index]; the last one stays, a calendar repeat needs a time. */
internal fun Reminder.withoutTime(index: Int, zone: ZoneId = ZoneId.systemDefault()): Reminder =
    withTimes(calendarTimes(zone).filterIndexed { i, _ -> i != index }, zone)

internal fun Reminder.withTimes(times: List<Int>, zone: ZoneId = ZoneId.systemDefault()): Reminder {
    val picked = times
        .filter { it in 0 until Reminder.MINUTES_PER_DAY }
        .distinct()
        .sorted()
        .take(Reminder.MAX_TIMES_PER_DAY)
        .toSet()
    if (picked.isEmpty()) return this
    val next = repeat.copy(timesOfDay = picked)
    return copy(
        repeat = next,
        // With times of its own the start only names the first day: from its midnight, so a
        // morning time on the start date is not cut off by an afternoon start left over from before.
        startAtMillis = if (hasStartMoment) startOfDay(dateOf(startAtMillis, zone), zone) else startAtMillis,
        // Two times an hour apart leave no room for an alert two hours ahead of each of them.
        earlyAlerts = earlyAlerts.filter { it < next.shortestGapMinutes },
    )
}

/**
 * Sets the time windows. An interval counts from the moment the reminder is switched on, so with a
 * window from 9:00 it would first go off at 9:17 or so. The first window therefore also sets the
 * start to its opening, unless the user already picked a start.
 *
 * [suggestedStart] is the start an earlier call set in this way, 0 for none. As long as the draft
 * still has exactly that start it follows the windows; any start the user picked is left alone.
 */
internal fun Reminder.withWindows(
    windows: List<TimeWindow>,
    suggestedStart: Long = 0L,
    nowMillis: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): Reminder {
    val startIsOurs = if (hasStartMoment) startAtMillis == suggestedStart else this.windows.isEmpty()
    return copy(
        windows = windows,
        startAtMillis = if (startIsOurs) openingOf(windows, nowMillis, zone) ?: 0L else startAtMillis,
    )
}

/**
 * When the window that is open now opened, or else when the next one opens. Null when no window
 * opens at a time of day: whole days have no opening worth lining up with.
 */
private fun openingOf(windows: List<TimeWindow>, nowMillis: Long, zone: ZoneId): Long? {
    val today = dateOf(nowMillis, zone)
    // From yesterday, whose overnight window may still be open, to the same weekday next week.
    return (-1L..7L).flatMap { offset ->
        val date = today.plusDays(offset)
        windows
            .filter { !it.isAllDay && date.dayOfWeek.value in it.days }
            .mapNotNull { window ->
                val closeDate = if (window.isOvernight) date.plusDays(1) else date
                val close = if (window.endMinute >= Reminder.MINUTES_PER_DAY) {
                    startOfDay(closeDate.plusDays(1), zone)
                } else {
                    Reminder.startMomentOf(closeDate, window.endMinute, zone)
                }
                Reminder.startMomentOf(date, window.startMinute, zone).takeIf { close > nowMillis }
            }
    }.minOrNull()
}

/** Times of day only mean something for a calendar repeat; an interval keeps none once saved. */
internal fun Reminder.withoutStrayTimes(): Reminder =
    if (repeat.isCalendar || repeat.timesOfDay.isEmpty()) this else copy(repeat = repeat.copy(timesOfDay = emptySet()))

private fun nextFullHour(nowMillis: Long, zone: ZoneId): Long =
    LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
        .plusHours(1).withMinute(0).withSecond(0).withNano(0)
        .atZone(zone).toInstant().toEpochMilli()

private fun dateOf(epochMillis: Long, zone: ZoneId): LocalDate =
    Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

private fun startOfDay(date: LocalDate, zone: ZoneId): Long =
    date.atStartOfDay(zone).toInstant().toEpochMilli()
