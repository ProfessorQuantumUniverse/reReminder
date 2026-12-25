package com.olaf.rereminder.service

import com.olaf.rereminder.data.Reminder
import com.olaf.rereminder.data.Repeat
import com.olaf.rereminder.data.RepeatUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncActionTest {

    private val minute = 60_000L
    private val start = 1_790_000_000_000L

    /** Hourly from [start], ending half an hour after the third event: [start] + 0, 1 h, 2 h. */
    private val ending = Reminder(
        id = 1,
        repeat = Repeat(RepeatUnit.TIME, 60),
        startAtMillis = start,
        endAtMillis = start + 150 * minute,
    )
    private val afterLast = start + 120 * minute

    @Test
    fun `a running reminder is armed, unless everything is paused`() {
        assertEquals(SyncAction.ARM, syncAction(ending, masterEnabled = true, nowMillis = start))
        assertEquals(SyncAction.CLEAR, syncAction(ending, masterEnabled = false, nowMillis = start))
    }

    @Test
    fun `past its last event a reminder switches itself off`() {
        val armed = ending.copy(nextTriggerAt = 0L, nextEventAt = 0L)

        assertFalse(armed.offOnceEnded(afterLast).enabled)
        // Still one to go: it stays on.
        val running = ending.copy(nextTriggerAt = start + 120 * minute)
        assertTrue(running.offOnceEnded(start + 90 * minute).enabled)
    }

    @Test
    fun `a reminder without an end stays on even with nothing armed`() {
        val never = ending.copy(endAtMillis = 0L, nextTriggerAt = 0L)

        assertTrue(never.offOnceEnded(afterLast).enabled)
    }

    @Test
    fun `the snoozed last alarm of an ended reminder still rings`() {
        val ended = ending.copy(enabled = false, snoozeUntil = afterLast + 10 * minute)

        assertEquals(SyncAction.KEEP_SNOOZE, syncAction(ended, masterEnabled = true, nowMillis = afterLast))
        assertTrue(snoozeRings(ended, masterEnabled = true, nowMillis = afterLast + 10 * minute))
    }

    @Test
    fun `switching a reminder off drops its snooze`() {
        val off = ending.copy(enabled = false, snoozeUntil = start + 40 * minute)

        assertEquals(SyncAction.CLEAR, syncAction(off, masterEnabled = true, nowMillis = start + 30 * minute))
        assertFalse(snoozeRings(off, masterEnabled = true, nowMillis = start + 40 * minute))
    }

    @Test
    fun `pausing everything drops even the last snooze`() {
        val ended = ending.copy(enabled = false, snoozeUntil = afterLast + 10 * minute)

        assertEquals(SyncAction.CLEAR, syncAction(ended, masterEnabled = false, nowMillis = afterLast))
        assertFalse(snoozeRings(ended, masterEnabled = false, nowMillis = afterLast + 10 * minute))
    }
}
