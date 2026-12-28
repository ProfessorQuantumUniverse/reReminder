# Changelog

All notable changes to reReminder are documented here.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Fixed

- **A new reminder could say "Paused" without a reason.** That happened while the "All reminders"
  switch was off. The list now says "All off" instead, and saving a reminder then explains it
  and offers to turn the switch on.
- **Time windows started a few minutes late.** Adding a time window now sets the start to its
  opening, so "every 30 minutes from 9:00" goes off at 9:00 and not at 9:17. A start you picked
  yourself stays, and so do existing reminders.

## [4.3] — 2026-12-25

Early alerts that can ring, clearer icons, and alarms you can always stop.

### Added

- **Early alerts as an alarm (#16).** The early alerts dialog asks whether they arrive as a
  notification or an alarm, separately from the event itself. Notification stays the default.
  An early alarm has no snooze, because the event it announces still rings by itself.
- A Ko-fi link at the end of the settings. The Google Play version does not contain it.

### Changed

- **A clock for alarms, a bell for notifications (#27)**, in the list and in the status bar.
  Thanks to @pietrohansel.

### Fixed

- **An alarm could ring with no way to stop it (#26)** when notifications were blocked. Opening
  the app while an alarm rings now leads straight to the alarm screen.
- A reminder without a message no longer shows or speaks "Your message" (#29). Thanks to @gruvw.

## [4.2] — 2026-11-23

Several times a day, monthly rules by weekday, and an app that fits every screen.

### Added

- **Several times a day (#25).** A day, week or month repeat can go off at up to twelve times
  of day, so "pills at 07:00 and 19:00" or "Thu and Sun at 15:00 and 17:00" is one reminder.
  The editor stays as simple as before: Start names the day, one Time row the time. Tap the
  time for the clock, and "Another time" under it adds a second one; only reminders with two
  or more times get a small list behind the row. Early alerts stay shorter than the gap
  between two times. Thanks to @gruvw.
- **Monthly by weekday (#22).** The months tab of the repeat dialog can switch from days of
  the month to a weekday: the first to fourth or the last Monday … Sunday of every month,
  pre-set from the start date. Day 31 of the days of the month is now labelled "Last day",
  which is what it always meant.

### Changed

- **Text fits small phones and large text.** Editor rows keep their title whole and wrap a
  long value between words; segmented buttons shrink their labels together instead of cutting
  them; all text hyphenates where the language allows; a reminder card's repeat line may take
  two lines.
- **Dialogs fit tablets and phones held sideways.** Dialog contents scroll instead of being
  cut off; the repeat dialog puts the wheel next to the days and the start dialog its header
  next to the calendar when the screen is short.
- **Material 3 Expressive shapes** for the chosen colour, a running reminder's badge, a
  finished setup step and the ringing alarm.
- The debug build installs next to the release app as "reReminder Debug", and CI keeps its
  APK for 30 days (#24). Thanks to @gruvw.

### Fixed

- In landscape, the header and the list no longer draw under the side navigation bar or the
  camera cutout (#24). Thanks to @gruvw.
- "Reminder" instead of "timer" in the remaining places, in English and German (#23). Thanks
  to @gruvw.

## [4.1] — 2026-11-05

Back up your reminders, and alarms that can't get stuck ringing.

### Added

- **Export and import (#21).** Settings → Backup saves all reminders and settings to a JSON
  file wherever you like, through the system file picker, so no storage permission is
  needed. Importing adds the reminders to your list, leaving out the ones already there, or
  replaces the list after asking once more; the settings come along if you want. Files are
  checked before anything changes: a file that isn't an export, comes from a newer version or
  holds no reminders is turned down with a clear message, and values a hand edit broke are put
  back into range. Tones that don't exist on the new phone fall back to the default. The
  app's own `reminders.json` and the 3.x format can be imported too.
- **Swiping away a ringing alarm (#20).** Android 14 and later let you swipe away an alarm's
  notification. That used to leave the alarm ringing with no way back to it; now it dismisses
  the alarm, or snoozes it if you choose so under Settings → Alerts. Thanks to @punch-github.

### Fixed

- A tap on Dismiss or Snooze, or a swipe, that lands just after another alarm took over no
  longer stops or snoozes the new alarm instead of the one it was meant for.

## [4.0.1] — 2026-10-12

A hotfix for time windows.

### Fixed

- **Time windows respect the interval (#15).** A window no longer restarts the reminder at
  its opening: the interval alone decides when the next event is, and the window only decides
  whether it may go off. The opening of a window is no longer an event of its own, and early
  alerts that would land outside the windows — ahead of an opening, or at the end of one
  window for the first event of the next — stay quiet. To line the events up with a window,
  set the start to its opening; the editor now says so under the windows.
- A reminder whose interval never lands inside its windows says so in the list instead of
  "No days selected".
- An alarm that cannot take over the screen falls back to a notification with the reminder's
  sound, not a silent one.

## [4.0] — 2026-10-10

More ways to repeat, a real alarm mode, sounds that finally do what you pick, and a core
rebuilt to fire reliably.

### Added

- **Custom repeat (#7).** Besides minutes and hours, a reminder can repeat every N days,
  weeks or months. Weekly reminders can pick their weekdays ("every 2 weeks on Mon and
  Thu"), monthly ones their days of the month ("every 3 months on the 15th"; the 29th–31st
  fall on the last day of shorter months). Calendar repeats fire at the start time's time of
  day and stay there across daylight saving changes.
- **Several time windows per reminder (#7),** e.g. Mon–Fri 09:00–17:00 plus Sat 10:00–12:00.
- **Early alerts (#11).** Up to three heads-ups before each event (5 min to 1 day ahead).
  The notification says what is coming and when ("In 10 min · 10:30").
- **Alarm mode (#10).** Per reminder, choose Notification or Alarm. An alarm covers the lock
  screen and keeps ringing and vibrating until you dismiss or snooze it, and goes quiet
  after five minutes with a "missed" note. The snooze length is set in Settings.
- **A sound per reminder (#13):** the default, a tone of its own, the message read aloud, or
  silence — with a preview. Whether a reminder speaks is now its own choice rather than one
  app-wide setting.
- **Sound, vibrate or mute in one tap:** a button above the list switches every reminder,
  alarms included, between sounding as set, vibrating only and staying silent.
- **Speak at the volume of (#9):** spoken reminders can follow the notification, media or
  alarm volume. New installs use notification volume; existing users keep media.
- **List tools (#8):** swipe a reminder away to delete it (with Undo), sort by next alert or
  drag your own order, and an optional compact list that shows only the name and when it is
  next due.
- A quiet "missed" notification when an alarm or a dated reminder could not ring because the
  phone was off.

### Changed

- **The sound you pick is the sound you hear (#12).** Android fixes a notification
  channel's sound when the channel is created, so reReminder now keeps one channel per sound
  and switches channels when you pick another one; unused channels are removed again. Changes
  take effect immediately, a reminder set to silent really is silent, and sound and vibration
  no longer play twice. (Playing the sound from the app itself is not an option: Android 17
  mutes audio that background apps start.)
- "Ringtone" in Settings is now "Notification sound", with a separate "Alarm sound"; these are
  what a reminder's "Default" sound plays. The global "Sound enabled" and "Sound or
  text-to-speech" settings are gone — reminders that relied on them were switched to speech or
  silence on update, so nothing sounds different.
- `{next}` names the next event and includes the day when it isn't today (#11).
- Alerts respect Do Not Disturb, silent and vibrate mode (Android itself plays the tone), and
  stay quiet when notifications are blocked.
- Spoken reminders duck other audio instead of talking over it.

### Fixed

- Reminders without a start date no longer drift later with every late alarm; every reminder
  now runs on a fixed grid.
- Daily reminders kept their 09:00 across daylight saving changes only by luck; calendar
  repeats now compute in local time.
- Reminders fire after a reboot even before the phone is unlocked (data now lives in
  device-protected storage).
- Allowing exact alarms again re-arms reminders straight away instead of on the next app start.
- Sound and speech can no longer be cut off mid-way when Android reclaims the app, and two
  reminders firing together no longer silence each other.
- A damaged reminders file is kept aside instead of being replaced by an empty list.

## [3.0] — 2026-07-27

The single-reminder limit is gone. reReminder now runs as many independent loops as you
need, each with its own schedule and message.

### Added

- **Multiple reminders.** Create any number of reminders, each with its own interval, name,
  message and accent colour. Every reminder counts down independently — toggling or editing
  one never restarts another.
- **Schedules.** Restrict a reminder to specific weekdays and to a time window such as
  08:00–17:00. Windows may cross midnight (e.g. 22:00–06:00). Outside its window a reminder
  stays quiet and shows when it will next start. The schedule is off by default and lives
  behind a single switch, so simple reminders stay simple.
- **Message variables.** Insert `{time}`, `{date}`, `{day}`, `{name}`, `{interval}` or
  `{next}` into a reminder's text and it is filled in the moment the reminder fires. The
  editor shows a live preview.
- **Master switch.** Pause every reminder at once without losing each reminder's own
  on/off state, and see which reminder is up next and when.
- **Reliability check** in the settings: live status for exact-alarm permission and battery
  optimisation, each linking straight to the relevant system screen, plus the
  dontkillmyapp.com guide for manufacturer restrictions.
- **Per-reminder sound and vibration** toggles, on top of the app-wide alert settings.
- **German translation**, with per-app language support on Android 13+.
- **Made with passion in Europe** 🇪🇺 badge on the settings and start screens.

### Changed

- Rebuilt the reminder list around independent reminder cards with live countdowns,
  schedule summaries and an empty state.
- Rebuilt the editor around what actually defines a reminder: name and interval first,
  everything else quiet below. Variables and the schedule fold away until you need them.
- Notifications now use the reminder's name as the title and support long text, so several
  reminders can be visible at once instead of overwriting each other.
- Text-to-Speech follows the device language instead of always speaking German.
- Refreshed the Material 3 theme: full light/dark colour scheme, dynamic colour on
  Android 12+, edge-to-edge layout and a complete type scale.
- Updated the toolchain to Gradle 9.6, Android Gradle Plugin 9.3, Kotlin 2.4 and
  Compose BOM 2026.06, targeting Android SDK 37.
- Release builds are now minified and resource-shrunk.

### Fixed

- **Reminders could stop forever after a single failure.** The next alarm is now armed
  before the notification is posted, so a broken ringtone, a dead TTS engine or the process
  being killed mid-alert can no longer break the loop.
- **Reminders were lost on reboot.** `BootReceiver` was declared in the manifest but the
  class did not exist, and its intent filter required a data URI that boot broadcasts never
  carry — so reminders silently stopped after every restart.
- **Clock and timezone changes** now trigger a full reschedule; time windows are local-time
  based and were left pointing at the old wall clock.
- Exact-alarm permission is checked before scheduling; if it has been revoked, reminders
  fall back to inexact alarms instead of disappearing.
- Removed a dangling `<service>` declaration for a class that did not exist, and dropped
  the unused `FOREGROUND_SERVICE` and `WAKE_LOCK` permissions.
- Fixed the status-bar icon contrast being inverted in the previous theme.

### Removed

- Unused dependencies: Room, KSP, WorkManager, Navigation, Preference, ConstraintLayout and
  data/view binding, along with the dead XML layouts left over from the pre-Compose version.

### Migration

Your existing reminder is carried over automatically and becomes the first entry in the new
list, keeping its interval, message and alert settings.

## [2.0] — 2025

A major update with a complete rewrite of the app.

### Added

- Text-to-Speech, vibration and sound settings.
- "Don't Kill My App" integration: a one-time warning on devices with aggressive background
  process management.

### Changed

- Complete redesign using Jetpack Compose.
- More reliable alarms and notifications.

[4.2]: https://github.com/ProfessorQuantumUniverse/reReminder/releases/tag/v4.2
[4.1]: https://github.com/ProfessorQuantumUniverse/reReminder/releases/tag/v4.1
[4.0.1]: https://github.com/ProfessorQuantumUniverse/reReminder/releases/tag/v4.0.1
[4.0]: https://github.com/ProfessorQuantumUniverse/reReminder/releases/tag/v4.0
[3.0]: https://github.com/ProfessorQuantumUniverse/reReminder/releases/tag/v3.0
[2.0]: https://github.com/ProfessorQuantumUniverse/reReminder/releases/tag/v2.0
