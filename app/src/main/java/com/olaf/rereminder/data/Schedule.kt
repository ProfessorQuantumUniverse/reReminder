package com.olaf.rereminder.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * One alert the scheduler can arm.
 *
 * [eventAt] is the moment the reminder is about; [alertAt] is when the user hears about it —
 * the same moment, or [offsetMinutes] earlier for an early alert.
 */
data class Alert(
    val alertAt: Long,
    val eventAt: Long,
    val offsetMinutes: Int = 0,
) {
    val isEarly: Boolean get() = offsetMinutes > 0
}

/*
 * The schedule math. Everything here is pure — no Android, no clock — so it is covered by plain
 * unit tests, including daylight saving changes.
 *
 * Interval reminders fire on one grid, `anchor + k·interval`. A pinned start fires at the start
 * itself; a timer that was simply switched on fires one interval after that. Windows only filter
 * the grid — they never restart it (#15): a window opening is not an event of its own, and early
 * alerts that would land outside the windows stay quiet, so nothing sounds while a window is
 * closed. To line the events up with a window, pin the start to its opening.
 *
 * Calendar reminders are walked date by date in local time, and every date fires at each of the
 * repeat's times of day — the start moment's own time of day when it names none. The start moment
 * stays the floor: a time of day that falls before it on the first date is simply not an event.
 *
 * An end only cuts the grid off: the events before it are the same as without one.
 */

/**
 * The first event strictly after [fromMillis], or null when the schedule can never match or has
 * no event left before its end.
 */
fun Reminder.nextEventAfter(fromMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
    if (!isSchedulable) return null
    if (hasEnd && fromMillis >= lastCountedMillis) return null
    val event = if (repeat.isCalendar) {
        nextCalendarEventAfter(fromMillis, zone)
    } else {
        nextIntervalEventAfter(fromMillis, zone)
    }
    return event?.takeIf { !hasEnd || it <= lastCountedMillis }
}

/**
 * The last moment an event still counts at: anywhere in the minute of the end. An event at the
 * end time goes off, even when its grid runs a few seconds off the minute — an interval switched
 * on at 14:00:37 goes off at 17:30:37, and an end at 17:30 is meant to include it.
 */
private val Reminder.lastCountedMillis: Long
    get() = endAtMillis - Math.floorMod(endAtMillis, MINUTE) + MINUTE - 1

/**
 * What a reminder with an end has left: [count] events, the last of them at [lastAt]. Past
 * [MAX_COUNTED_EVENTS] counting stops, and [count] is one more than that with no [lastAt].
 */
data class EventsLeft(val count: Int, val lastAt: Long?) {
    /** Too many to count: the editor says "more than 999", the list leaves the count out. */
    val isMany: Boolean get() = count > MAX_COUNTED_EVENTS
}

/** Beyond this many events a count says "more than", which is all anybody needs to know then. */
const val MAX_COUNTED_EVENTS = 999

/**
 * The events still ahead after [fromMillis] until the reminder's end. Null when it never ends, or
 * can never fire at all.
 */
fun Reminder.eventsLeftAfter(fromMillis: Long, zone: ZoneId = ZoneId.systemDefault()): EventsLeft? {
    if (!hasEnd || !isSchedulable) return null
    var count = 0
    var last: Long? = null
    var event = nextEventAfter(fromMillis, zone)
    while (event != null) {
        count++
        if (count > MAX_COUNTED_EVENTS) return EventsLeft(count, lastAt = null)
        last = event
        event = nextEventAfter(event, zone)
    }
    return EventsLeft(count, last)
}

/** True when [eventAt] is the reminder's last event before its end. */
fun Reminder.isLastEvent(eventAt: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    hasEnd && isSchedulable && nextEventAfter(eventAt, zone) == null

/**
 * True when the reminder has an end and nothing left to go off for before it. An ended reminder
 * is switched off and can't be switched on again until its end moves.
 */
fun Reminder.hasEnded(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    isLastEvent(nowMillis, zone)

/**
 * Whether switching the reminder on at [nowMillis] leaves it anything to go off for before its
 * end. Switching on starts the countdown afresh, so that is the grid this counts on.
 */
fun Reminder.canSwitchOn(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    !copy(anchorMillis = nowMillis).hasEnded(nowMillis, zone)

/**
 * The first alert strictly after [fromMillis]: an event itself, or an early alert ahead of one.
 */
fun Reminder.nextAlertAfter(fromMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Alert? {
    val maxGap = repeat.shortestGapMinutes
    val offsets = (listOf(0) + earlyAlerts.filter { it > 0 && it < maxGap })
        .distinct()
        .take(Reminder.MAX_EARLY_ALERTS + 1)
    val maxOffsetMillis = offsets.max() * MINUTE

    var best: Alert? = null
    var event = nextEventAfter(fromMillis, zone)
    var guard = 0
    while (event != null && guard++ < MAX_EVENTS_TO_SCAN) {
        // No later event can produce an alert earlier than the best one found so far.
        if (best != null && event - maxOffsetMillis >= best.alertAt) break
        for (offset in offsets) {
            val alertAt = event - offset * MINUTE
            // Events always lie inside the windows; an early alert ahead of one may not (#15).
            if (offset > 0 && !isInsideWindowsAt(alertAt, zone)) continue
            if (alertAt > fromMillis && (best == null || alertAt < best.alertAt)) {
                best = Alert(alertAt = alertAt, eventAt = event, offsetMinutes = offset)
            }
        }
        if (offsets.size == 1) break
        event = nextEventAfter(event, zone)
    }
    return best
}

/** True when [alertAt] is an alert this schedule really produces — not a stale leftover. */
fun Reminder.producesAlertAt(alertAt: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    nextAlertAfter(alertAt - 1, zone)?.alertAt == alertAt

/**
 * Whether [epochMillis] falls inside one of the reminder's windows. Reminders without windows
 * (and calendar reminders) are always "inside" once their start moment has passed.
 */
fun Reminder.isWithinWindowsAt(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    epochMillis >= startAtMillis && isInsideWindowsAt(epochMillis, zone)

/** Whether [epochMillis] falls inside one of the windows, whatever the start moment. */
private fun Reminder.isInsideWindowsAt(epochMillis: Long, zone: ZoneId): Boolean {
    if (repeat.isCalendar || windows.isEmpty()) return true

    // Checked window by window rather than through the merged spans: the list asks this several
    // times a second for every card.
    val dateTime = Instant.ofEpochMilli(epochMillis).atZone(zone)
    val minuteOfDay = dateTime.hour * 60 + dateTime.minute
    val today = dateTime.dayOfWeek.value
    val yesterday = dateTime.minusDays(1).dayOfWeek.value
    return activeWindows.any { window ->
        when {
            window.isAllDay -> today in window.days
            // Either the part of a window that opened today, or the tail of yesterday's.
            window.isOvernight -> (today in window.days && minuteOfDay >= window.startMinute) ||
                (yesterday in window.days && minuteOfDay < window.endMinute)

            else -> today in window.days && minuteOfDay in window.startMinute until window.endMinute
        }
    }
}

// --- Interval reminders ----------------------------------------------------------------------

private fun Reminder.nextIntervalEventAfter(fromMillis: Long, zone: ZoneId): Long? {
    val interval = repeat.every * MINUTE
    // Should never be 0 once the scheduler has run, but a fresh draft has no anchor yet.
    val anchor = effectiveAnchor.takeIf { it > 0L } ?: fromMillis
    val pinned = hasStartMoment
    val first = gridAfter(anchor, pinned, interval, fromMillis)

    if (activeWindows.isEmpty()) return first

    // The first tick from [first] on that lands inside an active stretch. A grid whose interval
    // keeps slipping past short windows can take a while to hit one, so look well ahead — but not
    // past the end, where nothing counts any more.
    var pivot = first
    val horizon = (first + WINDOW_SEARCH_DAYS * DAY).let { if (hasEnd) minOf(it, lastCountedMillis + 1) else it }
    while (pivot < horizon) {
        for (span in activeSpans(pivot, zone)) {
            if (span.close <= first) continue
            val tick = if (span.open <= first) first else gridAfter(anchor, pinned, interval, span.open - 1)
            if (tick < span.close) return tick
        }
        pivot += SPAN_LOOKAHEAD_DAYS * DAY
    }
    return null
}

/** The first tick of `base + k·interval` after [after]; `k` starts at 0 only if [includeBase]. */
private fun gridAfter(base: Long, includeBase: Boolean, interval: Long, after: Long): Long {
    val first = if (includeBase) 0L else 1L
    val k = if (after < base) first else maxOf(first, (after - base) / interval + 1)
    return base + k * interval
}

/** A stretch of active time; [open] is [Long.MIN_VALUE] when it reaches back past the scan. */
private data class Span(val open: Long, val close: Long)

/**
 * The merged active stretches from a week before [aroundMillis] to a week and a bit after it.
 * Looking back a week is what lets "Mon–Fri, all day" be seen as one stretch from Monday 00:00.
 */
private fun Reminder.activeSpans(aroundMillis: Long, zone: ZoneId): List<Span> {
    val center = Instant.ofEpochMilli(aroundMillis).atZone(zone).toLocalDate()
    val firstDate = center.minusDays(SPAN_LOOKBACK_DAYS)
    val lastDate = center.plusDays(SPAN_LOOKAHEAD_DAYS)
    val scanStart = firstDate.atStartOfDay(zone).toInstant().toEpochMilli()

    val raw = mutableListOf<Span>()
    var date = firstDate
    while (!date.isAfter(lastDate)) {
        val weekday = date.dayOfWeek.value
        for (window in activeWindows) {
            if (weekday !in window.days) continue
            val open = if (window.isAllDay) {
                date.atStartOfDay(zone).toInstant().toEpochMilli()
            } else {
                localMillis(date, window.startMinute, zone)
            }
            val close = when {
                window.isAllDay -> date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                window.isOvernight -> localMillis(date.plusDays(1), window.endMinute, zone)
                else -> localMillis(date, window.endMinute, zone)
            }
            if (close > open) raw += Span(open, close)
        }
        date = date.plusDays(1)
    }

    val merged = mutableListOf<Span>()
    for (span in raw.sortedBy { it.open }) {
        val last = merged.lastOrNull()
        if (last != null && span.open <= last.close) {
            merged[merged.lastIndex] = last.copy(close = maxOf(last.close, span.close))
        } else {
            merged += span
        }
    }
    // A stretch that already runs at the start of the scan may have begun earlier still.
    return merged.map { if (it.open <= scanStart) it.copy(open = Long.MIN_VALUE) else it }
}

private fun localMillis(date: LocalDate, minuteOfDay: Int, zone: ZoneId): Long =
    if (minuteOfDay >= Reminder.MINUTES_PER_DAY) {
        date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    } else {
        date.atTime(Reminder.minuteToLocalTime(minuteOfDay)).atZone(zone).toInstant().toEpochMilli()
    }

// --- Calendar reminders ----------------------------------------------------------------------

private fun Reminder.nextCalendarEventAfter(fromMillis: Long, zone: ZoneId): Long? {
    val anchor = effectiveAnchor.takeIf { it > 0L } ?: return null
    val anchorAt = Instant.ofEpochMilli(anchor).atZone(zone)
    val anchorDate = anchorAt.toLocalDate()
    val every = repeat.every.coerceAtLeast(1)

    // The repeat picks the dates, these pick the times of day on each of them. A repeat without
    // times of its own still follows its start moment, down to the second it was pinned at.
    val times: List<LocalTime> = repeat.activeTimes
        .map { Reminder.minuteToLocalTime(it) }
        .ifEmpty { listOf(anchorAt.toLocalTime()) }

    /**
     * The first event [date] can still produce: the earliest of its times that is both ahead of
     * [fromMillis] and not before the start moment. Null when the whole date is behind us.
     */
    fun firstEventOn(date: LocalDate): Long? = times
        .map { date.atTime(it).atZone(zone).toInstant().toEpochMilli() }
        .filter { it > fromMillis && it >= anchor }
        .minOrNull()

    val fromDate = Instant.ofEpochMilli(fromMillis).atZone(zone).toLocalDate()
    val startDate = maxOf(anchorDate, fromDate)

    return when (repeat.unit) {
        RepeatUnit.DAYS -> {
            val elapsed = ChronoUnit.DAYS.between(anchorDate, startDate)
            val date = anchorDate.plusDays(ceilDiv(elapsed, every.toLong()) * every)
            // That date is today at the earliest, so the answer is either a time still to come on
            // it, or the first time of the next date in the cycle.
            firstEventOn(date) ?: firstEventOn(date.plusDays(every.toLong()))
        }

        RepeatUnit.WEEKS -> {
            val weekdays = repeat.weekdays.ifEmpty { setOf(anchorDate.dayOfWeek.value) }
            val anchorWeek = anchorDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            var date = startDate
            repeat((every * 7 + 7) * 2) {
                val week = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val weeksApart = ChronoUnit.WEEKS.between(anchorWeek, week)
                if (weeksApart % every == 0L && date.dayOfWeek.value in weekdays) {
                    firstEventOn(date)?.let { return it }
                }
                date = date.plusDays(1)
            }
            null
        }

        RepeatUnit.MONTHS -> {
            val monthDays = repeat.monthDays.ifEmpty { setOf(anchorDate.dayOfMonth) }
            // "The first Friday" (#22) replaces the days of the month when it is set.
            val weekday = repeat.monthWeekday?.takeIf { it.isValid }
            val anchorMonth = YearMonth.from(anchorDate)
            var month = YearMonth.from(startDate)
            repeat(every * 2 + 2) {
                if (ChronoUnit.MONTHS.between(anchorMonth, month) % every == 0L) {
                    val dates = if (weekday != null) {
                        listOf(weekday.dateIn(month))
                    } else {
                        monthDays.map { month.atDay(it.coerceIn(1, month.lengthOfMonth())) }
                    }
                    // Dates in order, so the first one with an event left is the earliest event.
                    dates
                        .distinct()
                        .sorted()
                        .filter { it >= anchorDate }
                        .firstNotNullOfOrNull { firstEventOn(it) }
                        ?.let { return it }
                }
                month = month.plusMonths(1)
            }
            null
        }

        RepeatUnit.TIME -> null
    }
}

private fun ceilDiv(a: Long, b: Long): Long = if (a <= 0L) 0L else (a + b - 1) / b

private const val MINUTE = 60_000L
private const val MAX_EVENTS_TO_SCAN = 16
private const val SPAN_LOOKBACK_DAYS = 8L
private const val SPAN_LOOKAHEAD_DAYS = 9L
private const val DAY = 24 * 60 * MINUTE

/** How far ahead an interval reminder with windows searches for a tick inside one. */
private const val WINDOW_SEARCH_DAYS = 400L
