package com.olaf.rereminder.ui.editor

import com.olaf.rereminder.data.Reminder
import com.olaf.rereminder.data.Repeat
import com.olaf.rereminder.data.RepeatUnit
import com.olaf.rereminder.data.TimeWindow
import com.olaf.rereminder.data.nextEventAfter
import org.junit.Assert.assertEquals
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

    // --- Time windows set the start to their opening ---------------------------------------------

    private val interval = Reminder(id = 1, repeat = Repeat(RepeatUnit.TIME, 30))
    private val office = TimeWindow() // Mon–Fri, 9:00–17:00

    // 2026-10-05 is a Monday.
    @Test
    fun `the first window makes the reminder go off at its opening`() {
        val now = at(2026, 10, 5, 8, 47)
        val reminder = interval.withWindows(listOf(office), nowMillis = now, zone = zone)

        assertEquals(at(2026, 10, 5, 9), reminder.startAtMillis)
        assertEquals(at(2026, 10, 5, 9), reminder.copy(anchorMillis = now).nextEventAfter(now, zone))
        assertEquals(at(2026, 10, 6, 9), reminder.nextEventAfter(at(2026, 10, 5, 17), zone))
    }

    @Test
    fun `inside an open window the start is when it opened`() {
        val now = at(2026, 10, 5, 10, 5)
        val reminder = interval.withWindows(listOf(office), nowMillis = now, zone = zone)

        assertEquals(at(2026, 10, 5, 9), reminder.startAtMillis)
        assertEquals(at(2026, 10, 5, 10, 30), reminder.nextEventAfter(now, zone))
    }

    @Test
    fun `after closing time the start is the next opening`() {
        val friday = at(2026, 10, 9, 17)
        assertEquals(
            at(2026, 10, 12, 9),
            interval.withWindows(listOf(office), nowMillis = friday, zone = zone).startAtMillis,
        )
        val onlyMonday = office.copy(days = setOf(1))
        assertEquals(
            at(2026, 10, 12, 9),
            interval.withWindows(listOf(onlyMonday), nowMillis = at(2026, 10, 5, 18), zone = zone).startAtMillis,
        )
    }

    @Test
    fun `an overnight window still open from yesterday counts as open`() {
        val night = TimeWindow(days = Reminder.ALL_DAYS, startMinute = 22 * 60, endMinute = 6 * 60)
        val reminder = interval.withWindows(listOf(night), nowMillis = at(2026, 10, 6, 3), zone = zone)

        assertEquals(at(2026, 10, 5, 22), reminder.startAtMillis)
    }

    @Test
    fun `the suggested start follows the window and goes with it`() {
        val now = at(2026, 10, 5, 8)
        val first = interval.withWindows(listOf(office), nowMillis = now, zone = zone)
        val later = first.withWindows(
            listOf(office.copy(startMinute = 10 * 60 + 15)), first.startAtMillis, now, zone,
        )
        assertEquals(at(2026, 10, 5, 10, 15), later.startAtMillis)

        assertEquals(0L, later.withWindows(emptyList(), later.startAtMillis, now, zone).startAtMillis)
    }

    @Test
    fun `a start the user picked is never moved`() {
        val now = at(2026, 10, 5, 8)
        val picked = interval.copy(startAtMillis = at(2026, 10, 5, 9))

        val on = picked.withWindows(listOf(office), nowMillis = now, zone = zone)
        val moved = on.withWindows(listOf(office.copy(startMinute = 600)), nowMillis = now, zone = zone)
        val off = moved.withWindows(emptyList(), nowMillis = now, zone = zone)

        assertEquals(List(3) { picked.startAtMillis }, listOf(on, moved, off).map { it.startAtMillis })
    }

    @Test
    fun `right away stays right away when a window already exists`() {
        val existing = interval.copy(windows = listOf(office))
        val edited = existing.withWindows(
            listOf(office.copy(startMinute = 600)), nowMillis = at(2026, 10, 5, 8), zone = zone,
        )
        assertEquals(0L, edited.startAtMillis)
    }

    @Test
    fun `whole days and windows without a day suggest no start`() {
        val now = at(2026, 10, 5, 8)
        val allDay = TimeWindow(startMinute = 0, endMinute = Reminder.MINUTES_PER_DAY)
        assertEquals(0L, interval.withWindows(listOf(allDay), nowMillis = now, zone = zone).startAtMillis)
        val noDay = office.copy(days = emptySet())
        assertEquals(0L, interval.withWindows(listOf(noDay), nowMillis = now, zone = zone).startAtMillis)
    }
}
