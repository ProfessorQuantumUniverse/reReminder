<div align="center">

<!-- LOGO SECTION (Replace logo.png with your actual icon path if you have one, or remove the line) -->
<img src="https://f-droid.org/repo/com.olaf.rereminder/en-US/icon_aiOSb0fdfk1h7O19yluROnyuQXCTRj71hDcih8BUEig=.png" alt="reReminder Logo" width="120" height="120" />

# reReminder

**The Loop that keeps you in the Loop.**

A powerful, open-source Android application for recurring reminders.  
Perfect for workouts, medication, hydration, productivity techniques (Pomodoro), or simply keeping track of time.

<!-- BADGES START -->
[![GitHub release (latest by date)](https://img.shields.io/github/v/release/ProfessorQuantumUniverse/reReminder?label=GitHub%20release)](https://github.com/ProfessorQuantumUniverse/reReminder/releases)
[![License](https://img.shields.io/github/license/ProfessorQuantumUniverse/reReminder)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84)](https://www.android.com/)
[![Code Size](https://img.shields.io/github/languages/code-size/ProfessorQuantumUniverse/reReminder)](https://github.com/ProfessorQuantumUniverse/reReminder)
![GitHub Downloads](https://img.shields.io/github/downloads/ProfessorQuantumUniverse/reReminder/total)
![Downloads on F-Droid](https://img.shields.io/endpoint?url=https%3A%2F%2Fprofessorquantumuniverse.github.io%2FStatsTracker%2Fbadges%2Frereminder-fdroid.json&logo=f-droid&label=Downloads%20on%20F-Droid)
<!-- BADGES END -->

<br />

<!-- INSTALL BUTTONS START -->
<p align="center">
  <a href="https://f-droid.org/packages/com.olaf.rereminder/"><img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png" alt="Get it on F-Droid" height="80"></a>
  <a href="https://play.google.com/store/apps/details?id=com.olaf.rereminder"><img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" alt="Get it on Google Play" height="80"></a>
  <a href="https://github.com/ProfessorQuantumUniverse/reReminder/releases/latest"><img src="https://raw.githubusercontent.com/Kunzisoft/Github-badge/main/get-it-on-github.png" alt="Get it on GitHub" height="80"></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/ProfessorQuantumUniverse/reReminder"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="80"></a>
</p>
<!-- INSTALL BUTTONS END -->

</div>

> [!CAUTION]
> ## Keep Android Open
> Android FOSS is under threat. From 2026/2027 onward, Google will require developer verification for all Android apps on certified devices, including those installed outside of the Play Store. If you care about the freedom to control your devices and care about the privacy of you data, please contact your representative and make your voice heard. To know about it more go to https://keepandroidopen.org/

---

## 🚀 Overview

**reReminder** is designed for one simple purpose: **Reliability**. Whether you need a chime every 5 minutes to correct your posture, a vibration to sip water, or a voice telling you the time, reReminder handles it without draining your battery or invading your privacy.

It runs in the background, wakes up exactly when it needs to, and goes back to sleep. Simple.

Since **3.0** you are no longer limited to a single reminder: run as many independent loops as you like, each with its own interval, schedule and message.

## ✨ Key Features

### Multiple reminders
*   **As many loops as you need:** "Take a walk" every 50 minutes and "Sit or stand" every 20 minutes run side by side, each counting down independently.
*   **Colour coded:** Give every reminder its own accent so the list stays readable at a glance.
*   **Master switch:** Pause everything with one toggle, and see which reminder is up next and when, without losing each reminder's individual state.
*   **Your list, your way:** Swipe to delete (with Undo), sort by next alert or drag your own order, and switch to a compact list.

### Repeat the way you need
*   **Minutes to months:** Every 20 minutes, every 2 days, every 2 weeks on Mon and Thu, or every 3 months on the 15th.
*   **By weekday or month end:** The first Friday or the last Sunday of every month, or the last day of the month, whatever its length.
*   **Several times a day:** A day, week or month repeat can carry up to twelve times of day — twice a day at 07:00 and 19:00, or Thu and Sun at 15:00 and 17:00, as one reminder.
*   **Early alerts:** Get a heads-up 10 and 5 minutes (or up to a day) before each event, as a notification or an alarm.
*   **Start when you want:** Pin the first alert to a date and time, or simply start right away.
*   **End when you want:** Set an end date and see how many reminders are left; once over, it simply switches off.

### Schedules
*   **Pick your days and hours:** Run an interval reminder only Mon–Fri 08:00–17:00, only on weekends, or both: a reminder can have several time windows. Windows may cross midnight (22:00–06:00) for night shifts.
*   **Off by default:** A new reminder simply runs at any time. The schedule is one switch away when you want it, and invisible when you don't.

### Alerts
*   **Notification or alarm:** A gentle notification, or a full-screen alarm that keeps ringing until you dismiss or snooze it.
*   **Swipe to stop an alarm:** On Android 14 and later you can swipe away a ringing alarm's notification; that dismisses the alarm. Under **Swiping away a ringing alarm** in Settings it can snooze instead, for your snooze length.
*   **A sound per reminder:** The default, a tone of its own, the message read aloud (text-to-speech), or silence.
*   **Sound, vibrate, mute:** One tap above the list switches every reminder between sounding, vibrating only and silence.
*   **Speak at the right volume:** Spoken reminders can follow the notification, media or alarm volume, so a muted video doesn't swallow them.
*   **Dynamic text:** Insert values that are filled in the moment the reminder fires, `{time}`, `{date}`, `{day}`, `{name}`, `{interval}` and `{next}`, with a live preview while you type.
*   **Haptic Control:** Customizable vibration patterns.

### Built to actually fire
*   **Exact alarms** that survive Doze, reboots (even before the phone is unlocked), app updates, and clock or timezone changes.
*   **No drift:** Every reminder runs on a fixed grid, and daily reminders stay at their time across daylight saving changes.
*   **Respects your phone:** Quiet during Do Not Disturb, vibration only on vibrate. Alarms are the exception, as they should be.
*   **Reliability check** in the settings: see at a glance whether exact alarms are permitted and whether battery optimisation is holding your reminders back, and jump straight to the right system screen to fix it.
*   **Self-healing loop:** the next alarm is armed before the notification is even posted, so a single failure can never break the chain.
*   **Export and import:** Save all reminders and settings to a JSON file wherever you like, through the system file picker, and bring them back on a new phone or after a reinstall. Import adds them to your list, skipping the ones already there, or replaces it.

### Look & feel
*   **Material 3** with dynamic colour on Android 12+, edge-to-edge layout, and a full light/dark theme.
*   **English and German**, with per-app language support on Android 13+.

## 🛡️ Privacy & Philosophy

I believe your phone belongs to **you**.

*   **100% Open Source**
*   **No Ads**
*   **No Tracking / Analytics**
*   **No Unnecessary Permissions**
*   **Offline First**, everything is stored on your device, and nothing leaves it unless you export it yourself.

## 📸 Screenshots

<div align="center">
  <!-- Replace specific paths with your actual screenshot paths -->
  <table>
    <tr>
      <td align="center"><b>Reminders</b></td>
      <td align="center"><b>Editor</b></td>
      <td align="center"><b>Settings</b></td>
    </tr>
    <tr>
      <td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="200" alt="Reminder list" /></td> <!-- ADD SCREENSHOTS TO A 'docs' FOLDER -->
      <td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="200" alt="Reminder editor" /></td>
      <td><img src="docs/screenshots/settings.png" width="200" alt="Settings" /></td>
    </tr>
  </table>
</div>

## 🛠️ Installation

### Option 1: Google Play Store
[Google Play](https://play.google.com/store/apps/details?id=com.olaf.rereminder)

### Option 2: F-Droid
[F-Droid](https://f-droid.org/de/packages/com.olaf.rereminder/)

### Option 3: Manual APK (GitHub)
1. Go to the [Releases](https://github.com/ProfessorQuantumUniverse/reReminder/releases) page.
2. Download the latest `.apk` file.
3. Install it on your Android device (you may need to allow installation from unknown sources).

## 🧑‍💻 Building from source

```bash
git clone https://github.com/ProfessorQuantumUniverse/reReminder.git
cd reReminder
./gradlew assembleDebug
```

| | |
|---|---|
| Language | Kotlin 2.4 |
| UI | Jetpack Compose (Material 3) |
| Build | Gradle 9.6 · Android Gradle Plugin 9.3 |
| SDK | min 26 (Android 8) · target 37 |
| JDK | 17 |
| Storage | A JSON file (kotlinx.serialization) in device-protected storage, no database, no network |

Reminders are scheduled with exact `AlarmManager` alarms; there is no background polling. Only a ringing alarm or a reminder being read aloud runs as a short-lived foreground service.

## 🤝 Contributing

Contributions are what make the open-source community such an amazing place to learn, inspire, and create. Any contributions you make are **greatly appreciated**.

1. Fork the Project
2. Create your Feature Branch (`git checkout -b feature/AmazingFeature`)
3. Commit your Changes (`git commit -m 'Add some AmazingFeature'`)
4. Push to the Branch (`git push origin feature/AmazingFeature`)
5. Open a Pull Request

See [CHANGELOG.md](CHANGELOG.md) for the release history.

## 📄 License

Distributed under the GNU General Public License v3.0 License. See `LICENSE` for more information.

---

<div align="center">
<a href="https://ko-fi.com/professorquantumuniverse"><img src="https://ko-fi.com/img/githubbutton_sm.svg" alt="Support me on Ko-fi" height="30"></a>
<br /><br />

🇪🇺 Made with passion in Europe, with ❤️ for the Android Community
</div>

## Star History

<a href="https://www.star-history.com/?repos=professorquantumuniverse%2Frereminder&type=date&releases=&legend=top-left">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=professorquantumuniverse/rereminder&type=date&theme=dark&legend=top-left" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=professorquantumuniverse/rereminder&type=date&legend=top-left" />
   <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=professorquantumuniverse/rereminder&type=date&legend=top-left" />
 </picture>
</a>
