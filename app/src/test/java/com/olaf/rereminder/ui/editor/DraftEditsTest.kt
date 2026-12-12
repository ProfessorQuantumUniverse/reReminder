package com.olaf.rereminder.ui.editor

import com.olaf.rereminder.data.Reminder
import com.olaf.rereminder.data.Repeat
import com.olaf.rereminder.data.RepeatUnit
import com.olaf.rereminder.data.nextEventAfter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class DraftEditsTest {

    private val zone: ZoneId = ZoneId.of("Europe/Berlin")

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private val daily = Repeat(RepeatUnit.DAYS, 1)

    @Test
    fun `adding a second time keeps the first one, taken from the start`() {
        val reminder = Reminder(id = 1, repeat = daily, startAtMillis = at(2026, 10, 5, 7, 0))

        val twice = reminder.withTime(-1, 19 * 60, zone)

        assertEquals(setOf(7 * 60, 19 * 60), twice.repeat.timesOfDay)
        assertEquals(listOf(7 * 60, 19 * 60), twice.calendarTimes(zone))
    }

    @Test
    fun `once times are set the start only names the day`() {
        // Started at 15:00: the 7:00 picked afterwards must still go off on that first day.
        val reminder = Reminder(id = 1, repeat = daily, startAtMillis = at(2026, 10, 5, 15, 0))

        val morning = reminder.withTime(0, 7 * 60, zone)

        assertEquals(at(2026, 10, 5, 0, 0), morning.startAtMillis)
        assertEquals(at(2026, 10, 5, 7, 0), morning.nextEventAfter(at(2026, 10, 4, 12, 0), zone))
    }

    @Test
    fun `picking a new start date keeps the times of day`() {
        val reminder = Reminder(
            id = 1,
            repeat = daily.copy(timesOfDay = setOf(7 * 60, 19 * 60)),
            startAtMillis = at(2026, 10, 5, 0, 0),
        )

        val moved = reminder.withStartDate(LocalDate.of(2026, 10, 12), zone)

        assertEquals(at(2026, 10, 12, 0, 0), moved.startAtMillis)
        assertEquals(setOf(7 * 60, 19 * 60), moved.repeat.timesOfDay)
        assertEquals(at(2026, 10, 12, 7, 0), moved.nextEventAfter(at(2026, 10, 1, 0, 0), zone))
    }

    @Test
    fun `a reminder from before times of day keeps its time when its date moves`() {
        val legacy = Reminder(id = 1, repeat = daily, startAtMillis = at(2026, 10, 5, 9, 30))

        val moved = legacy.withStartDate(LocalDate.of(2026, 10, 8), zone)

        assertEquals(listOf(9 * 60 + 30), moved.calendarTimes(zone))
        assertEquals(at(2026, 10, 8, 9, 30), moved.nextEventAfter(at(2026, 10, 1, 0, 0), zone))
    }

    @Test
    fun `the last time of day cannot be removed`() {
        val reminder = Reminder(id = 1, repeat = daily.copy(timesOfDay = setOf(8 * 60)), startAtMillis = at(2026, 10, 5, 0, 0))

        assertEquals(setOf(8 * 60), reminder.withoutTime(0, zone).repeat.timesOfDay)
    }

    @Test
    fun `times survive a detour through an interval but are not saved with one`() {
        val twice = Reminder(
            id = 1,
            repeat = daily.copy(timesOfDay = setOf(7 * 60, 19 * 60)),
            startAtMillis = at(2026, 10, 5, 0, 0),
        )

        val interval = twice.withRepeat(Repeat(RepeatUnit.TIME, 120), zone = zone)
        val back = interval.withRepeat(Repeat(RepeatUnit.WEEKS, 1), zone = zone)

        assertEquals(setOf(7 * 60, 19 * 60), back.repeat.timesOfDay)
        assertTrue(interval.withoutStrayTimes().repeat.timesOfDay.isEmpty())
    }

    @Test
    fun `an interval made from a calendar repeat starts at its first time`() {
        val twice = Reminder(
            id = 1,
            repeat = daily.copy(timesOfDay = setOf(7 * 60, 19 * 60)),
            startAtMillis = at(2026, 10, 5, 0, 0),
        )

        val interval = twice.withRepeat(Repeat(RepeatUnit.TIME, 120), zone = zone)

        assertEquals(at(2026, 10, 5, 7, 0), interval.startAtMillis)
    }

    @Test
    fun `a calendar repeat without a start gets the next full hour`() {
        val now = at(2026, 10, 5, 13, 20)
        val fresh = Reminder(id = 1, repeat = Repeat(RepeatUnit.TIME, 30))

        val calendar = fresh.withRepeat(daily, nowMillis = now, zone = zone)

        assertEquals(at(2026, 10, 5, 14, 0), calendar.startAtMillis)
        assertEquals(listOf(14 * 60), calendar.calendarTimes(zone))
    }

    @Test
    fun `early alerts longer than the gap between two times are dropped`() {
        val reminder = Reminder(
            id = 1,
            repeat = daily,
            startAtMillis = at(2026, 10, 5, 7, 0),
            earlyAlerts = listOf(180, 30),
        )

        assertEquals(listOf(30), reminder.withTime(-1, 9 * 60, zone).earlyAlerts)
    }

    // --- An end ------------------------------------------------------------------------------

    @Test
    fun `a day with two times can end between them`() {
        val reminder = Reminder(
            id = 1,
            repeat = daily.copy(timesOfDay = setOf(7 * 60, 19 * 60)),
            startAtMillis = at(2026, 10, 5, 0, 0),
        )

        val ending = reminder.withEnd(at(2026, 10, 7, 12, 0))

        assertEquals(at(2026, 10, 7, 12, 0), ending.endAtMillis)
        assertEquals(at(2026, 10, 7, 7, 0), ending.nextEventAfter(at(2026, 10, 6, 20, 0), zone))
        assertNull(ending.nextEventAfter(at(2026, 10, 7, 7, 0), zone))
    }

    @Test
    fun `an end is kept as picked, and no end clears it`() {
        val reminder = Reminder(id = 1, repeat = Repeat(RepeatUnit.TIME, 30), startAtMillis = at(2026, 10, 5, 9, 0))

        val ending = reminder.withEnd(at(2026, 10, 7, 17, 45))

        assertEquals(at(2026, 10, 7, 17, 45), ending.endAtMillis)
        assertEquals(0L, ending.withEnd(0L).endAtMillis)
        // Trying another repeat leaves the end alone.
        assertEquals(at(2026, 10, 7, 17, 45), ending.withRepeat(daily, zone = zone).endAtMillis)
    }

    @Test
    fun `the end picker suggests a week on, at the last time of day of a calendar repeat`() {
        val now = at(2026, 10, 5, 13, 20)
        val interval = Reminder(id = 1, repeat = Repeat(RepeatUnit.TIME, 30))
        val later = Reminder(
            id = 1,
            repeat = daily.copy(timesOfDay = setOf(7 * 60, 19 * 60)),
            startAtMillis = at(2026, 10, 20, 0, 0),
        )

        assertEquals(at(2026, 10, 12, 13, 0), interval.suggestedEnd(now, zone))
        assertEquals(at(2026, 10, 27, 19, 0), later.suggestedEnd(now, zone))
    }

    @Test
    fun `an end can't be picked before the start, nor before today`() {
        val now = at(2026, 10, 5, 13, 20)
        val started = Reminder(id = 1, repeat = daily, startAtMillis = at(2026, 9, 1, 0, 0))
        val later = started.copy(startAtMillis = at(2026, 10, 20, 0, 0))

        assertEquals(LocalDate.of(2026, 10, 5), started.earliestEndDate(now, zone))
        assertEquals(LocalDate.of(2026, 10, 20), later.earliestEndDate(now, zone))
        assertEquals(LocalDate.of(2026, 10, 5), Reminder(id = 1).earliestEndDate(now, zone))
    }

    @Test
    fun `the end picker opens on the end, unless that day can't be picked any more`() {
        val now = at(2026, 10, 5, 13, 20)
        val reminder = Reminder(id = 1, repeat = Repeat(RepeatUnit.TIME, 30))
        val ahead = reminder.copy(endAtMillis = at(2026, 10, 9, 17, 0))
        val ended = reminder.copy(endAtMillis = at(2026, 10, 1, 17, 0))

        assertEquals(at(2026, 10, 9, 17, 0), ahead.endPickerSeed(now, zone))
        assertEquals(at(2026, 10, 12, 13, 0), ended.endPickerSeed(now, zone))
        assertEquals(at(2026, 10, 12, 13, 0), reminder.endPickerSeed(now, zone))
    }
}
