package com.olaf.rereminder.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ScheduleTest {

    private val zone: ZoneId = ZoneId.of("Europe/Berlin")

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun every(minutes: Int) = Repeat(RepeatUnit.TIME, minutes)

    private fun Reminder.next(from: Long) = nextEventAfter(from, zone)

    // --- Interval reminders without windows --------------------------------------------------

    @Test
    fun `a timer switched on fires one interval after the anchor`() {
        val anchor = at(2026, 9, 22, 14, 0)
        val reminder = Reminder(id = 1, repeat = every(30), anchorMillis = anchor)

        assertEquals(at(2026, 9, 22, 14, 30), reminder.next(anchor))
    }

    @Test
    fun `a late delivery does not push the grid later`() {
        val anchor = at(2026, 9, 22, 14, 0)
        val reminder = Reminder(id = 1, repeat = every(30), anchorMillis = anchor)

        // The 14:30 alarm arrived 4 minutes late; the next one is still on the grid.
        assertEquals(at(2026, 9, 22, 15, 0), reminder.next(at(2026, 9, 22, 14, 34)))
    }

    @Test
    fun `a future start moment is the first event, whatever the interval`() {
        val start = at(2026, 10, 6, 13, 47)
        val reminder = Reminder(id = 1, repeat = every(5), startAtMillis = start)
        val now = at(2026, 9, 22, 14, 0)

        assertTrue(reminder.isPending(now))
        assertEquals(start, reminder.next(now))
    }

    @Test
    fun `once the start moment has passed the interval takes over`() {
        val start = at(2026, 9, 22, 9, 0)
        val reminder = Reminder(id = 1, repeat = every(60), startAtMillis = start)

        assertFalse(reminder.isPending(start))
        assertEquals(at(2026, 9, 22, 10, 0), reminder.next(start))
    }

    // --- Windows -----------------------------------------------------------------------------

    private val workHours = TimeWindow(days = Reminder.WEEKDAYS, startMinute = 9 * 60, endMinute = 17 * 60)

    @Test
    fun `outside its window a timer waits for the next tick inside it`() {
        val reminder = Reminder(
            id = 1,
            repeat = every(30),
            windows = listOf(workHours),
            anchorMillis = at(2026, 9, 22, 10, 7),
        )
        // Tuesday 20:00 → Wednesday 09:07: the grid runs on through the night, 09:00 is not on it.
        val first = reminder.next(at(2026, 9, 22, 20, 0))
        assertEquals(at(2026, 9, 23, 9, 7), first)
        assertEquals(at(2026, 9, 23, 9, 37), reminder.next(first!!))
    }

    @Test
    fun `the last event of the day is the last tick before the window closes`() {
        val reminder = Reminder(
            id = 1,
            repeat = every(45),
            windows = listOf(workHours),
            anchorMillis = at(2026, 9, 1, 12, 0),
        )
        // The grid hits 09:00 every day (32 × 45 min = 24 h). 17:15 is past closing, so Friday
        // rolls over to Monday's 09:00.
        assertEquals(at(2026, 9, 28, 9, 0), reminder.next(at(2026, 9, 25, 16, 30)))
    }

    @Test
    fun `switching on inside a window counts from that moment`() {
        val anchor = at(2026, 9, 22, 10, 7)
        val reminder = Reminder(id = 1, repeat = every(30), windows = listOf(workHours), anchorMillis = anchor)

        assertEquals(at(2026, 9, 22, 10, 37), reminder.next(anchor))
    }

    @Test
    fun `a start moment outside the window waits for the first tick inside it`() {
        val reminder = Reminder(
            id = 1,
            repeat = every(30),
            windows = listOf(workHours),
            startAtMillis = at(2026, 9, 22, 3, 10),
        )
        assertEquals(at(2026, 9, 22, 9, 10), reminder.next(at(2026, 9, 21, 20, 0)))
    }

    @Test
    fun `a start moment on an excluded weekday waits for the next selected day`() {
        val reminder = Reminder(
            id = 1,
            repeat = every(30),
            windows = listOf(TimeWindow(days = Reminder.WEEKDAYS, startMinute = 0, endMinute = Reminder.MINUTES_PER_DAY)),
            startAtMillis = at(2026, 9, 26, 10, 0), // Saturday
        )
        assertEquals(at(2026, 9, 28, 0, 0), reminder.next(at(2026, 9, 22, 8, 0)))
    }

    @Test
    fun `an overnight window runs across midnight`() {
        val night = TimeWindow(days = Reminder.ALL_DAYS, startMinute = 22 * 60, endMinute = 6 * 60)
        val reminder = Reminder(id = 1, repeat = every(120), windows = listOf(night), anchorMillis = at(2026, 9, 1, 12, 0))

        assertEquals(at(2026, 9, 22, 22, 0), reminder.next(at(2026, 9, 22, 12, 0)))
        assertEquals(at(2026, 9, 23, 0, 0), reminder.next(at(2026, 9, 22, 22, 0)))
        assertEquals(at(2026, 9, 23, 4, 0), reminder.next(at(2026, 9, 23, 2, 0)))
        assertEquals(at(2026, 9, 23, 22, 0), reminder.next(at(2026, 9, 23, 4, 0)))
        assertTrue(reminder.isWithinWindowsAt(at(2026, 9, 23, 1, 0), zone))
        assertFalse(reminder.isWithinWindowsAt(at(2026, 9, 23, 12, 0), zone))
    }

    @Test
    fun `several windows per reminder share one grid`() {
        val weekdays = workHours
        val saturday = TimeWindow(days = setOf(6), startMinute = 10 * 60, endMinute = 12 * 60)
        val reminder = Reminder(
            id = 1,
            repeat = every(60),
            windows = listOf(weekdays, saturday),
            anchorMillis = at(2026, 9, 1, 12, 0),
        )
        // Friday 17:00 → Saturday 10:00, 11:00, then Monday 09:00.
        assertEquals(at(2026, 9, 26, 10, 0), reminder.next(at(2026, 9, 25, 17, 0)))
        assertEquals(at(2026, 9, 26, 11, 0), reminder.next(at(2026, 9, 26, 10, 0)))
        assertEquals(at(2026, 9, 28, 9, 0), reminder.next(at(2026, 9, 26, 11, 0)))
    }

    @Test
    fun `consecutive all-day windows read as one stretch`() {
        val allWeekdays = TimeWindow(days = Reminder.WEEKDAYS, startMinute = 0, endMinute = Reminder.MINUTES_PER_DAY)
        val reminder = Reminder(id = 1, repeat = every(50), windows = listOf(allWeekdays), anchorMillis = at(2026, 9, 1, 12, 0))
        // The grid runs on through the weekend: its first weekday tick is Monday 00:40, not 00:00,
        // and no restart at midnight either — 28 × 50 min later it is Tuesday 00:00.
        assertEquals(at(2026, 9, 28, 0, 40), reminder.next(at(2026, 9, 27, 12, 0)))
        assertEquals(at(2026, 9, 29, 0, 0), reminder.next(at(2026, 9, 28, 23, 50)))
    }

    // --- Issue #15: windows filter the grid, they never restart it ----------------------------

    @Test
    fun `a window opening is not an event of its own`() {
        val reminder = Reminder(
            id = 1,
            repeat = every(60),
            windows = listOf(workHours),
            anchorMillis = at(2026, 9, 21, 10, 7),
        )
        // Monday's last tick is 16:07; Tuesday picks up at 09:07, never at the 09:00 opening.
        assertEquals(at(2026, 9, 22, 9, 7), reminder.next(at(2026, 9, 21, 16, 7)))
        assertEquals(at(2026, 9, 22, 10, 7), reminder.next(at(2026, 9, 22, 9, 7)))
    }

    @Test
    fun `the interval alone decides when the next event is`() {
        // Every 7 h from Monday 09:00, Mon–Fri 09:00–17:00: the ticks in between the windows are
        // skipped, the rhythm is kept.
        val reminder = Reminder(
            id = 1,
            repeat = every(7 * 60),
            windows = listOf(workHours),
            startAtMillis = at(2026, 9, 21, 9, 0),
        )
        assertEquals(at(2026, 9, 21, 16, 0), reminder.next(at(2026, 9, 21, 9, 0)))
        // 23:00 and 06:00 are outside.
        assertEquals(at(2026, 9, 22, 13, 0), reminder.next(at(2026, 9, 21, 16, 0)))
        // 20:00 and 03:00 are outside.
        assertEquals(at(2026, 9, 23, 10, 0), reminder.next(at(2026, 9, 22, 13, 0)))
        // 17:00 is the closing moment, which already counts as outside.
        assertEquals(at(2026, 9, 24, 14, 0), reminder.next(at(2026, 9, 23, 10, 0)))
    }

    @Test
    fun `early alerts outside the windows stay quiet`() {
        val morning = TimeWindow(days = Reminder.WEEKDAYS, startMinute = 8 * 60, endMinute = 12 * 60)
        val afternoon = TimeWindow(days = Reminder.WEEKDAYS, startMinute = 13 * 60, endMinute = 17 * 60)
        val reminder = Reminder(
            id = 1,
            repeat = every(120),
            windows = listOf(morning, afternoon),
            startAtMillis = at(2026, 9, 21, 8, 0),
            earlyAlerts = listOf(60),
        )

        fun alertsFrom(from: Long, count: Int): List<Alert> {
            var after = from
            return List(count) { reminder.nextAlertAfter(after, zone)!!.also { after = it.alertAt } }
        }

        // 07:00 would be ahead of the morning window, 11:00 would announce 12:00 — which falls in
        // the lunch break and so is no event at all — and 17:00 closes the afternoon.
        assertEquals(
            listOf(
                Alert(at(2026, 9, 21, 8, 0), at(2026, 9, 21, 8, 0), 0),
                Alert(at(2026, 9, 21, 9, 0), at(2026, 9, 21, 10, 0), 60),
                Alert(at(2026, 9, 21, 10, 0), at(2026, 9, 21, 10, 0), 0),
                Alert(at(2026, 9, 21, 13, 0), at(2026, 9, 21, 14, 0), 60),
                Alert(at(2026, 9, 21, 14, 0), at(2026, 9, 21, 14, 0), 0),
                Alert(at(2026, 9, 21, 15, 0), at(2026, 9, 21, 16, 0), 60),
                Alert(at(2026, 9, 21, 16, 0), at(2026, 9, 21, 16, 0), 0),
                Alert(at(2026, 9, 22, 8, 0), at(2026, 9, 22, 8, 0), 0),
            ),
            alertsFrom(at(2026, 9, 20, 20, 0), 8),
        )
        assertFalse(reminder.producesAlertAt(at(2026, 9, 22, 7, 0), zone))
    }

    @Test
    fun `a grid that rarely meets a short window still finds it`() {
        // Every 25 h slips an hour a day past a one-hour window: back in it after 24 days.
        val reminder = Reminder(
            id = 1,
            repeat = every(25 * 60),
            windows = listOf(TimeWindow(days = Reminder.ALL_DAYS, startMinute = 9 * 60, endMinute = 10 * 60)),
            startAtMillis = at(2026, 9, 21, 9, 0),
        )
        assertEquals(at(2026, 10, 16, 9, 0), reminder.next(at(2026, 9, 21, 9, 0)))
    }

    @Test
    fun `a grid that never meets its windows gives up`() {
        val reminder = Reminder(
            id = 1,
            repeat = every(24 * 60),
            windows = listOf(TimeWindow(days = Reminder.ALL_DAYS, startMinute = 12 * 60, endMinute = 13 * 60)),
            startAtMillis = at(2026, 9, 21, 8, 0),
        )
        assertNull(reminder.next(at(2026, 9, 21, 8, 0)))
        assertNull(reminder.nextAlertAfter(at(2026, 9, 21, 8, 0), zone))
    }

    @Test
    fun `a window without days can never fire`() {
        val reminder = Reminder(
            id = 1,
            windows = listOf(TimeWindow(days = emptySet())),
            startAtMillis = at(2026, 10, 1, 12, 0),
        )
        assertFalse(reminder.isSchedulable)
        assertNull(reminder.next(at(2026, 9, 22, 0, 0)))
    }

    // --- Calendar reminders ------------------------------------------------------------------

    @Test
    fun `every day at 09_00 stays at 09_00 across daylight saving`() {
        val reminder = Reminder(
            id = 1,
            repeat = Repeat(RepeatUnit.DAYS, 1),
            startAtMillis = at(2026, 3, 27, 9, 0),
        )
        // Clocks go forward in Berlin on 29 March 2026 and back on 25 October 2026.
        assertEquals(at(2026, 3, 29, 9, 0), reminder.next(at(2026, 3, 28, 9, 0)))
        assertEquals(at(2026, 3, 30, 9, 0), reminder.next(at(2026, 3, 29, 9, 0)))
        assertEquals(at(2026, 10, 26, 9, 0), reminder.next(at(2026, 10, 25, 9, 0)))
    }

    @Test
    fun `every 90 days counts from the start`() {
        val reminder = Reminder(id = 1, repeat = Repeat(RepeatUnit.DAYS, 90), startAtMillis = at(2026, 1, 10, 8, 0))

        assertEquals(at(2026, 1, 10, 8, 0), reminder.next(at(2026, 1, 1, 0, 0)))
        assertEquals(at(2026, 4, 10, 8, 0), reminder.next(at(2026, 1, 10, 8, 0)))
    }

    @Test
    fun `every 2 weeks on Monday and Thursday`() {
        // Anchor: Monday 5 Oct 2026, 07:30.
        val reminder = Reminder(
            id = 1,
            repeat = Repeat(RepeatUnit.WEEKS, 2, weekdays = setOf(1, 4)),
            startAtMillis = at(2026, 10, 5, 7, 30),
        )
        assertEquals(at(2026, 10, 5, 7, 30), reminder.next(at(2026, 10, 1, 0, 0)))
        assertEquals(at(2026, 10, 8, 7, 30), reminder.next(at(2026, 10, 5, 7, 30)))
        // The week of 12 Oct is skipped.
        assertEquals(at(2026, 10, 19, 7, 30), reminder.next(at(2026, 10, 8, 7, 30)))
    }

    @Test
    fun `weekly without chosen days repeats on the start's weekday`() {
        val reminder = Reminder(id = 1, repeat = Repeat(RepeatUnit.WEEKS, 1), startAtMillis = at(2026, 10, 7, 18, 0))
        assertEquals(at(2026, 10, 14, 18, 0), reminder.next(at(2026, 10, 7, 18, 0)))
    }

    @Test
    fun `monthly on the 31st falls back to the last day of shorter months`() {
        val reminder = Reminder(
            id = 1,
            repeat = Repeat(RepeatUnit.MONTHS, 1, monthDays = setOf(31)),
            startAtMillis = at(2026, 1, 31, 12, 0),
        )
        assertEquals(at(2026, 2, 28, 12, 0), reminder.next(at(2026, 1, 31, 12, 0)))
        assertEquals(at(2026, 3, 31, 12, 0), reminder.next(at(2026, 2, 28, 12, 0)))
        assertEquals(at(2026, 4, 30, 12, 0), reminder.next(at(2026, 3, 31, 12, 0)))
    }

    @Test
    fun `every 3 months on the 15th`() {
        val reminder = Reminder(id = 1, repeat = Repeat(RepeatUnit.MONTHS, 3), startAtMillis = at(2026, 1, 15, 10, 0))
        assertEquals(at(2026, 4, 15, 10, 0), reminder.next(at(2026, 1, 15, 10, 0)))
        assertEquals(at(2026, 7, 15, 10, 0), reminder.next(at(2026, 4, 20, 0, 0)))
    }

    @Test
    fun `a calendar reminder needs a start moment`() {
        val reminder = Reminder(id = 1, repeat = Repeat(RepeatUnit.DAYS, 1), anchorMillis = at(2026, 1, 1, 9, 0))
        assertFalse(reminder.isSchedulable)
        assertNull(reminder.next(at(2026, 1, 2, 0, 0)))
    }

    // --- Several times a day -----------------------------------------------------------------

    @Test
    fun `twice a day at 07_00 and 19_00`() {
        val reminder = Reminder(
            id = 1,
            repeat = Repeat(RepeatUnit.DAYS, 1, timesOfDay = setOf(7 * 60, 19 * 60)),
            startAtMillis = at(2026, 10, 5, 0, 0),
        )
        assertEquals(at(2026, 10, 5, 7, 0), reminder.next(at(2026, 10, 5, 0, 0)))
        assertEquals(at(2026, 10, 5, 19, 0), reminder.next(at(2026, 10, 5, 7, 0)))
        assertEquals(at(2026, 10, 6, 7, 0), reminder.next(at(2026, 10, 5, 19, 0)))
    }

    @Test
    fun `the start moment stays the floor when times are picked`() {
        // Pinned to Monday 15:00: Monday's 07:00 is behind the start, so 19:00 comes first.
        val reminder = Reminder(
            id = 1,
            repeat = Repeat(RepeatUnit.DAYS, 1, timesOfDay = setOf(7 * 60, 19 * 60)),
            startAtMillis = at(2026, 10, 5, 15, 0),
        )
        assertEquals(at(2026, 10, 5, 19, 0), reminder.next(at(2026, 10, 1, 0, 0)))
        assertEquals(at(2026, 10, 6, 7, 0), reminder.next(at(2026, 10, 5, 19, 0)))
    }

    @Test
    fun `three times a day every other day keeps the date cycle`() {
        val reminder = Reminder(
            id = 1,
            repeat = Repeat(RepeatUnit.DAYS, 2, timesOfDay = setOf(8 * 60, 13 * 60, 20 * 60)),
            startAtMillis = at(2026, 10, 5, 0, 0),
        )
        // Monday's three, then Wednesday's: the Tuesday in between is not on the cycle.
        assertEquals(at(2026, 10, 5, 13, 0), reminder.next(at(2026, 10, 5, 8, 0)))
        assertEquals(at(2026, 10, 5, 20, 0), reminder.next(at(2026, 10, 5, 13, 0)))
        assertEquals(at(2026, 10, 7, 8, 0), reminder.next(at(2026, 10, 5, 20, 0)))
    }

    @Test
    fun `weekly on Thursday and Sunday at 15_00 and 17_00`() {
        // Anchor: Thursday 8 Oct 2026.
        val reminder = Reminder(
            id = 1,
            repeat = Repeat(RepeatUnit.WEEKS, 1, weekdays = setOf(4, 7), timesOfDay = setOf(15 * 60, 17 * 60)),
            startAtMillis = at(2026, 10, 8, 0, 0),
        )
        assertEquals(at(2026, 10, 8, 15, 0), reminder.next(at(2026, 10, 8, 0, 0)))
        assertEquals(at(2026, 10, 8, 17, 0), reminder.next(at(2026, 10, 8, 15, 0)))
        // Thursday is done; Sunday picks the pair up again.
        assertEquals(at(2026, 10, 11, 15, 0), reminder.next(at(2026, 10, 8, 17, 0)))
        assertEquals(at(2026, 10, 11, 17, 0), reminder.next(at(2026, 10, 11, 15, 0)))
        assertEquals(at(2026, 10, 15, 15, 0), reminder.next(at(2026, 10, 11, 17, 0)))
    }

    @Test
    fun `every 2 weeks on Thursday and Sunday skips the week in between`() {
        val reminder = Reminder(
            id = 1,
            repeat = Repeat(RepeatUnit.WEEKS, 2, weekdays = setOf(4, 7), timesOfDay = setOf(15 * 60, 17 * 60)),
            startAtMillis = at(2026, 10, 8, 0, 0),
        )
        // Thu 8 and Sun 11 share a week, so both belong to the anchor's; the next pair is the 22nd.
        assertEquals(at(2026, 10, 11, 17, 0), reminder.next(at(2026, 10, 11, 15, 0)))
        assertEquals(at(2026, 10, 22, 15, 0), reminder.next(at(2026, 10, 11, 17, 0)))
    }

    @Test
    fun `monthly on the 1st and the 15th, morning and evening`() {
        val reminder = Reminder(
            id = 1,
            repeat = Repeat(RepeatUnit.MONTHS, 1, monthDays = setOf(1, 15), timesOfDay = setOf(8 * 60, 20 * 60)),
            startAtMillis = at(2026, 11, 1, 0, 0),
        )
        assertEquals(at(2026, 11, 1, 20, 0), reminder.next(at(2026, 11, 1, 8, 0)))
        assertEquals(at(2026, 11, 15, 8, 0), reminder.next(at(2026, 11, 1, 20, 0)))
        assertEquals(at(2026, 12, 1, 8, 0), reminder.next(at(2026, 11, 15, 20, 0)))
    }

    @Test
    fun `times of day survive a daylight saving change`() {
        // Clocks go forward in Berlin on Sunday 29 March 2026.
        val reminder = Reminder(
            id = 1,
            repeat = Repeat(RepeatUnit.DAYS, 1, timesOfDay = setOf(7 * 60, 19 * 60)),
            startAtMillis = at(2026, 3, 27, 0, 0),
        )
        assertEquals(at(2026, 3, 29, 7, 0), reminder.next(at(2026, 3, 28, 19, 0)))
        assertEquals(at(2026, 3, 29, 19, 0), reminder.next(at(2026, 3, 29, 7, 0)))
        assertEquals(at(2026, 3, 30, 7, 0), reminder.next(at(2026, 3, 29, 19, 0)))
    }

    @Test
    fun `a repeat without times of its own follows the start moment`() {
        val reminder = Reminder(
            id = 1,
            repeat = Repeat(RepeatUnit.DAYS, 1),
            startAtMillis = at(2026, 10, 5, 9, 30),
        )
        assertEquals(listOf(9 * 60 + 30), reminder.calendarTimes(zone))
        assertEquals(at(2026, 10, 6, 9, 30), reminder.next(at(2026, 10, 5, 9, 30)))
    }

    @Test
    fun `the shortest gap counts the times of day, not just the dates`() {
        // 07:00 and 09:00 every day: two hours apart, not twenty-four.
        assertEquals(120L, Repeat(RepeatUnit.DAYS, 1, timesOfDay = setOf(7 * 60, 9 * 60)).shortestGapMinutes)
        // 07:00 and 19:00 are twelve hours apart either way round.
        assertEquals(720L, Repeat(RepeatUnit.DAYS, 1, timesOfDay = setOf(7 * 60, 19 * 60)).shortestGapMinutes)
        // Weekly on Thursday and Sunday at 15:00 and 17:00: the two times of one day are closer
        // to each other than Thursday evening is to Sunday afternoon.
        assertEquals(
            120L,
            Repeat(RepeatUnit.WEEKS, 1, weekdays = setOf(4, 7), timesOfDay = setOf(15 * 60, 17 * 60)).shortestGapMinutes,
        )
    }

    @Test
    fun `an early alert longer than the gap between two times is ignored`() {
        val reminder = Reminder(
            id = 1,
            repeat = Repeat(RepeatUnit.DAYS, 1, timesOfDay = setOf(7 * 60, 9 * 60)),
            startAtMillis = at(2026, 10, 5, 0, 0),
            earlyAlerts = listOf(180, 30),
        )
        // 3 h would land before the previous event, 30 min announces each of them.
        assertEquals(
            Alert(at(2026, 10, 5, 6, 30), at(2026, 10, 5, 7, 0), 30),
            reminder.nextAlertAfter(at(2026, 10, 5, 0, 0), zone),
        )
        assertEquals(
            Alert(at(2026, 10, 5, 8, 30), at(2026, 10, 5, 9, 0), 30),
            reminder.nextAlertAfter(at(2026, 10, 5, 7, 0), zone),
        )
    }

    // --- Early alerts ------------------------------------------------------------------------

    @Test
    fun `early alerts come before their event, then the event itself`() {
        // The case from issue #11: an event every 3 h 30 min from 10:30, alerts 10 and 5 min ahead.
        val reminder = Reminder(
            id = 1,
            repeat = every(210),
            startAtMillis = at(2026, 10, 5, 10, 30),
            earlyAlerts = listOf(10, 5),
        )
        val first = reminder.nextAlertAfter(at(2026, 10, 5, 10, 0), zone)!!
        assertEquals(Alert(at(2026, 10, 5, 10, 20), at(2026, 10, 5, 10, 30), 10), first)

        val second = reminder.nextAlertAfter(first.alertAt, zone)!!
        assertEquals(Alert(at(2026, 10, 5, 10, 25), at(2026, 10, 5, 10, 30), 5), second)

        val event = reminder.nextAlertAfter(second.alertAt, zone)!!
        assertEquals(Alert(at(2026, 10, 5, 10, 30), at(2026, 10, 5, 10, 30), 0), event)

        val nextEarly = reminder.nextAlertAfter(event.alertAt, zone)!!
        assertEquals(Alert(at(2026, 10, 5, 13, 50), at(2026, 10, 5, 14, 0), 10), nextEarly)
    }

    @Test
    fun `early alerts as long as the interval are ignored`() {
        val reminder = Reminder(id = 1, repeat = every(10), anchorMillis = at(2026, 10, 5, 10, 0), earlyAlerts = listOf(10, 30))
        val alert = reminder.nextAlertAfter(at(2026, 10, 5, 10, 0), zone)!!
        assertEquals(0, alert.offsetMinutes)
        assertEquals(at(2026, 10, 5, 10, 10), alert.alertAt)
    }

    @Test
    fun `an early alert a day ahead of a weekly event`() {
        val reminder = Reminder(
            id = 1,
            repeat = Repeat(RepeatUnit.WEEKS, 1),
            startAtMillis = at(2026, 10, 9, 18, 0),
            earlyAlerts = listOf(24 * 60),
        )
        val alert = reminder.nextAlertAfter(at(2026, 10, 9, 18, 0), zone)!!
        assertEquals(Alert(at(2026, 10, 15, 18, 0), at(2026, 10, 16, 18, 0), 24 * 60), alert)
    }

    @Test
    fun `producesAlertAt rejects alerts the schedule no longer makes`() {
        val reminder = Reminder(id = 1, repeat = every(30), anchorMillis = at(2026, 10, 5, 10, 0))
        assertTrue(reminder.producesAlertAt(at(2026, 10, 5, 11, 0), zone))
        assertFalse(reminder.producesAlertAt(at(2026, 10, 5, 11, 10), zone))
    }

    // --- An end ------------------------------------------------------------------------------

    @Test
    fun `an event right on the end still happens, nothing after it`() {
        val reminder = Reminder(
            id = 1,
            repeat = every(30),
            anchorMillis = at(2026, 10, 5, 14, 0),
            endAtMillis = at(2026, 10, 5, 15, 30),
        )

        assertEquals(at(2026, 10, 5, 15, 30), reminder.next(at(2026, 10, 5, 15, 0)))
        assertNull(reminder.next(at(2026, 10, 5, 15, 30)))
        assertNull(reminder.nextAlertAfter(at(2026, 10, 5, 15, 30), zone))
    }

    @Test
    fun `the events left are counted up to the end, with the last of them`() {
        val reminder = Reminder(
            id = 1,
            repeat = every(30),
            anchorMillis = at(2026, 10, 5, 14, 0),
            endAtMillis = at(2026, 10, 5, 16, 10),
        )

        // 14:30, 15:00, 15:30 and 16:00.
        assertEquals(EventsLeft(4, at(2026, 10, 5, 16, 0)), reminder.eventsLeftAfter(at(2026, 10, 5, 14, 0), zone))
        assertEquals(EventsLeft(0, null), reminder.eventsLeftAfter(at(2026, 10, 5, 16, 0), zone))
        assertNull(reminder.copy(endAtMillis = 0L).eventsLeftAfter(at(2026, 10, 5, 14, 0), zone))
    }

    @Test
    fun `a calendar end at one of the times keeps it, between two times only the first`() {
        val reminder = Reminder(
            id = 1,
            repeat = Repeat(RepeatUnit.DAYS, 1, timesOfDay = setOf(7 * 60, 19 * 60)),
            startAtMillis = at(2026, 10, 5, 0, 0),
            endAtMillis = at(2026, 10, 7, 19, 0),
        )

        assertEquals(EventsLeft(6, at(2026, 10, 7, 19, 0)), reminder.eventsLeftAfter(at(2026, 10, 4, 12, 0), zone))
        assertFalse(reminder.isLastEvent(at(2026, 10, 7, 7, 0), zone))
        assertTrue(reminder.isLastEvent(at(2026, 10, 7, 19, 0), zone))

        val noon = reminder.copy(endAtMillis = at(2026, 10, 7, 12, 0))
        assertEquals(EventsLeft(5, at(2026, 10, 7, 7, 0)), noon.eventsLeftAfter(at(2026, 10, 4, 12, 0), zone))
        assertTrue(noon.isLastEvent(at(2026, 10, 7, 7, 0), zone))
    }

    @Test
    fun `an event in the minute of the end still happens, seconds and all`() {
        // Switched on at 14:00:37: every event lands 37 seconds past its minute.
        val reminder = Reminder(
            id = 1,
            repeat = every(30),
            anchorMillis = at(2026, 10, 5, 14, 0) + 37_000L,
            endAtMillis = at(2026, 10, 5, 15, 30),
        )

        assertEquals(at(2026, 10, 5, 15, 30) + 37_000L, reminder.next(at(2026, 10, 5, 15, 10)))
        assertNull(reminder.next(at(2026, 10, 5, 15, 30) + 37_000L))
        assertTrue(reminder.isLastEvent(at(2026, 10, 5, 15, 30) + 37_000L, zone))
    }

    @Test
    fun `once its last event has gone off a reminder has ended`() {
        val reminder = Reminder(
            id = 1,
            repeat = every(60),
            startAtMillis = at(2026, 10, 5, 9, 0),
            endAtMillis = at(2026, 10, 5, 11, 30),
        )

        assertFalse(reminder.hasEnded(at(2026, 10, 5, 10, 59), zone))
        assertTrue(reminder.hasEnded(at(2026, 10, 5, 11, 0), zone))
        assertFalse(reminder.canSwitchOn(at(2026, 10, 5, 11, 0), zone))
        assertFalse(reminder.copy(endAtMillis = 0L).hasEnded(at(2026, 10, 5, 11, 0), zone))
        assertTrue(reminder.copy(endAtMillis = at(2026, 10, 6, 0, 0)).canSwitchOn(at(2026, 10, 5, 11, 0), zone))
    }

    @Test
    fun `switching on counts afresh, so a near end can leave nothing to go off`() {
        val reminder = Reminder(
            id = 1,
            repeat = every(30),
            anchorMillis = at(2026, 10, 5, 9, 0),
            endAtMillis = at(2026, 10, 5, 10, 10),
        )
        val now = at(2026, 10, 5, 9, 45)

        // Running, 10:00 is still ahead; switched on now, the first one would be 10:15.
        assertFalse(reminder.hasEnded(now, zone))
        assertFalse(reminder.canSwitchOn(now, zone))
    }

    @Test
    fun `a reminder that can never fire has not ended`() {
        val noStart = Reminder(id = 1, repeat = Repeat(RepeatUnit.DAYS, 1), endAtMillis = at(2026, 10, 5, 12, 0))

        assertFalse(noStart.hasEnded(at(2026, 10, 6, 12, 0), zone))
        assertNull(noStart.eventsLeftAfter(at(2026, 10, 1, 12, 0), zone))
    }

    @Test
    fun `an end before the next window means no event at all`() {
        val reminder = Reminder(
            id = 1,
            repeat = every(30),
            windows = listOf(workHours),
            anchorMillis = at(2026, 9, 22, 10, 7),
            endAtMillis = at(2026, 9, 23, 8, 0),
        )

        assertNull(reminder.next(at(2026, 9, 22, 20, 0)))
        assertEquals(
            at(2026, 9, 23, 9, 7),
            reminder.copy(endAtMillis = at(2026, 9, 23, 9, 10)).next(at(2026, 9, 22, 20, 0)),
        )
    }

    @Test
    fun `past the cap the count says many and leaves the last one out`() {
        val reminder = Reminder(
            id = 1,
            repeat = every(1),
            anchorMillis = at(2026, 10, 5, 0, 0),
            endAtMillis = at(2026, 10, 7, 0, 0),
        )

        val left = reminder.eventsLeftAfter(at(2026, 10, 5, 0, 0), zone)!!
        assertTrue(left.isMany)
        assertNull(left.lastAt)
        assertFalse(EventsLeft(MAX_COUNTED_EVENTS, at(2026, 10, 6, 0, 0)).isMany)
    }

    @Test
    fun `startMomentOf builds the local moment the user picked`() {
        val millis = Reminder.startMomentOf(LocalDate.of(2026, 9, 23), 13 * 60 + 47, zone)

        assertEquals(at(2026, 9, 23, 13, 47), millis)
        assertEquals(LocalDateTime.of(2026, 9, 23, 13, 47), Reminder.localDateTimeOf(millis, zone))
    }
}
