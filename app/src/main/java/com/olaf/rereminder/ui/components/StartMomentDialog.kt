package com.olaf.rereminder.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.olaf.rereminder.R
import com.olaf.rereminder.data.Reminder
import com.olaf.rereminder.ui.format.formatStartDate
import com.olaf.rereminder.ui.format.formatStartMoment
import com.olaf.rereminder.ui.theme.Motion
import com.olaf.rereminder.ui.theme.tap
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters

private enum class Step { DATE, TIME }

/**
 * Picks the exact moment a reminder's loop begins — the thing beta testers noticed was missing:
 * a timer could say "every 30 minutes" but never "starting Wednesday at 09:00".
 *
 * Date first, then time, because that is the order people say it in. Both steps live in one
 * dialog and slide across, so choosing a start never costs two separate popups.
 *
 * Calendar repeats ask for the date only ([pickTime] false): their times of day have a row of
 * their own, so the dialog confirms straight from the calendar and returns that day's midnight.
 *
 * Built on a raw [Dialog] rather than an `AlertDialog`: Material's date grid asks for a fixed
 * 360dp, and an alert dialog's insets clip the last weekday column off it.
 *
 * The end of a reminder is picked with the same dialog: it passes its own [title], and its
 * [immediateLabel] chip ("No end") clears the end the way "Right away" un-pins a start.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartMomentDialog(
    initialMillis: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
    /** False for calendar repeats, which need a pinned date to count from. */
    allowImmediate: Boolean = true,
    /** False to ask for the day alone, for repeats whose times of day are set elsewhere. */
    pickTime: Boolean = true,
    /** Replaces the start's own title. */
    title: String? = null,
    /** Replaces "Right away" on the chip that confirms 0, i.e. no moment at all. */
    immediateLabel: String? = null,
    /** Days before this one can't be picked, in the calendar or by a shortcut; null allows any. */
    earliestDate: LocalDate? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val zone = remember { ZoneId.systemDefault() }

    val seed = remember(initialMillis) {
        if (initialMillis > 0L) {
            Reminder.localDateTimeOf(initialMillis, zone)
        } else {
            // Default to the next full hour: a sensible start nobody has to correct.
            LocalDateTime.now(zone).plusHours(1).withMinute(0).withSecond(0).withNano(0)
        }
    }

    var step by remember { mutableStateOf(Step.DATE) }

    val selectableDates = remember(earliestDate) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                earliestDate == null || !utcDate(utcTimeMillis).isBefore(earliestDate)

            override fun isSelectableYear(year: Int): Boolean = earliestDate == null || year >= earliestDate.year
        }
    }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = seed.toLocalDate().toUtcMillis(),
        selectableDates = selectableDates,
    )
    val timePickerState = rememberTimePickerState(
        initialHour = seed.hour,
        initialMinute = seed.minute,
        is24Hour = android.text.format.DateFormat.is24HourFormat(context),
    )

    // The date picker reports UTC midnight, so read it back in UTC before taking the date.
    val pickedDate: LocalDate = datePickerState.selectedDateMillis?.let(::utcDate) ?: seed.toLocalDate()

    val resultMillis = Reminder.startMomentOf(
        date = pickedDate,
        minuteOfDay = if (pickTime) timePickerState.hour * 60 + timePickerState.minute else 0,
        zone = zone,
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // Held sideways on a phone or a small tablet there is no room for the header, the calendar
        // and the buttons on top of each other: the header and buttons move left of the calendar.
        val screen = screenSize()
        val sideBySide = screen.height < SIDE_BY_SIDE_BELOW_HEIGHT_DP.dp && screen.width > screen.height

        val header: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = if (step == Step.DATE) {
                        Icons.Rounded.CalendarMonth
                    } else {
                        Icons.Rounded.Schedule
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = title
                        ?: stringResource(if (pickTime) R.string.start_dialog_title else R.string.start_dialog_date_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                // Always shows the whole moment, so switching steps never hides half the answer.
                Text(
                    text = if (pickTime) formatStartMoment(resultMillis) else formatStartDate(resultMillis),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
            }
        }

        val picker: @Composable (Modifier) -> Unit = { modifier ->
            Box(modifier = modifier.verticalScroll(rememberScrollState())) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val forward = targetState == Step.TIME
                        val enter = slideInHorizontally(Motion.spatial()) { w ->
                            if (forward) w else -w
                        } + fadeIn()
                        val exit = slideOutHorizontally(Motion.spatial()) { w ->
                            if (forward) -w else w
                        } + fadeOut()
                        enter togetherWith exit
                    },
                    label = "startStep",
                ) { current ->
                    when (current) {
                        Step.DATE -> DateStep(
                            zone = zone,
                            earliestDate = earliestDate,
                            immediateLabel = immediateLabel ?: stringResource(R.string.start_right_away),
                            onStartNow = if (allowImmediate) {
                                { onConfirm(0L) }
                            } else {
                                null
                            },
                            onPickShortcut = { date ->
                                datePickerState.selectedDateMillis = date.toUtcMillis()
                                // Selecting alone leaves the grid where it was, so "Next
                                // Monday" at the end of a month ticked a day nobody could see.
                                datePickerState.displayedMonthMillis =
                                    date.withDayOfMonth(1).toUtcMillis()
                            },
                            datePicker = {
                                DatePicker(
                                    state = datePickerState,
                                    title = null,
                                    headline = null,
                                    // The dialog already prints the chosen moment above, and
                                    // the toggle would otherwise sit alone in an empty band.
                                    showModeToggle = false,
                                )
                            },
                        )

                        Step.TIME -> Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            TimePicker(state = timePickerState)
                        }
                    }
                }
            }
    }

        val buttons: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (step) {
                    Step.DATE -> {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        Spacer(Modifier.width(8.dp))
                        if (!pickTime) {
                            Button(onClick = { view.tap(); onConfirm(resultMillis) }) {
                                Text(stringResource(R.string.action_ok))
                            }
                            return@Row
                        }
                        Button(onClick = { view.tap(); step = Step.TIME }) {
                            Text(stringResource(R.string.start_pick_time))
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.height(18.dp).width(18.dp),
                            )
                        }
                    }

                    Step.TIME -> {
                        TextButton(onClick = { view.tap(); step = Step.DATE }) {
                            Icon(
                                Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.height(18.dp).width(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.start_pick_date))
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { view.tap(); onConfirm(resultMillis) }) {
                            Text(stringResource(R.string.action_ok))
                        }
                    }
                }
            }
        }

        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 24.dp)
                .widthIn(max = if (sideBySide) 780.dp else 400.dp),
        ) {
            if (sideBySide) {
                Row(
                    modifier = Modifier.padding(vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        header()
                        Spacer(Modifier.height(24.dp))
                        buttons()
                    }
                    picker(Modifier.width(380.dp))
                }
            } else {
                Column(
                    modifier = Modifier.padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    header()
                    Spacer(Modifier.height(12.dp))
                    picker(Modifier.heightIn(max = 460.dp))
                    Spacer(Modifier.height(12.dp))
                    buttons()
                }
            }
        }
    }
}

/** Below this screen height, held sideways, the dialog lays header and calendar side by side: stacked it needs about this much. */
private const val SIDE_BY_SIDE_BELOW_HEIGHT_DP = 720

@Composable
private fun DateStep(
    zone: ZoneId,
    earliestDate: LocalDate?,
    immediateLabel: String,
    onStartNow: (() -> Unit)?,
    onPickShortcut: (LocalDate) -> Unit,
    datePicker: @Composable () -> Unit,
) {
    val view = LocalView.current
    val today = LocalDate.now(zone)
    Column {
        // Most start dates are a day or two out; the grid is for everything else.
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Un-pinning belongs here, next to the pinning: the editor row would otherwise need
            // a second control that only ever does one thing.
            if (onStartNow != null) {
                SuggestionChip(
                    onClick = { view.tap(); onStartNow() },
                    label = { Text(immediateLabel) },
                )
            }
            // A shortcut to a day the calendar would not let through is left out.
            listOf(
                R.string.start_today to today,
                R.string.start_tomorrow to today.plusDays(1),
                R.string.start_next_monday to today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)),
            ).forEach { (labelRes, date) ->
                if (earliestDate == null || !date.isBefore(earliestDate)) DateShortcut(labelRes, date, onPickShortcut)
            }
        }
        datePicker()
    }
}

@Composable
private fun DateShortcut(labelRes: Int, date: LocalDate, onPick: (LocalDate) -> Unit) {
    val view = LocalView.current
    SuggestionChip(
        onClick = { view.tap(); onPick(date) },
        label = { Text(stringResource(labelRes)) },
    )
}

private fun LocalDate.toUtcMillis(): Long =
    atTime(LocalTime.MIDNIGHT).toInstant(ZoneOffset.UTC).toEpochMilli()

/** The day a date picker value names: it counts in UTC midnights. */
private fun utcDate(utcMillis: Long): LocalDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
