# Tiny Office

An Android app that turns your recently used apps into miniature office workers.
Each app gets a desk, a monitor showing its icon, and a little person typing away.
Tap a worker to **send them home**, which asks Android to end that app's background
process and free up RAM.

- Recently used apps (last 10 min) are **working**; older ones are **napping** (Zzz).
- The header shows how much RAM is free, updated after each termination.
- Written in Kotlin with Jetpack Compose. The office is drawn on a single `Canvas`, no image assets.

## Build

Open the folder in **Android Studio** (Koala or newer) and press Run.
Or from the command line, with the Android SDK installed:

```
gradle wrapper --gradle-version 8.7   # once, generates ./gradlew
./gradlew assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug/`.
Pushing to GitHub also builds it automatically: see **Actions → Build APK → Artifacts**.

## First run

The app needs **Usage access** to know which apps you used recently. Tap
*Grant usage access*, find *Tiny Office* in the list and switch it on.
Everything stays on the device.

## What Android allows (please read)

Android does not let normal apps list every running process or see how much RAM each
app uses, so this app works with what is available:

- It lists apps you **used in the last 6 hours** (via `UsageStatsManager`), not a true task manager view.
- "Send home" calls `ActivityManager.killBackgroundProcesses()`. It works on apps in
  the background, but Android ignores it for the app on screen, and some phone makers
  (Xiaomi, Oppo, Samsung battery managers, etc.) limit it.
- For a hard stop, the dialog has a shortcut to the app's **App info** page where you can tap *Force stop*.
- Android may restart some apps on its own after they are ended.
- Per-app RAM use is not shown; only the phone's total/free RAM.

## Project layout

| File | What it does |
| --- | --- |
| `AppScanner.kt` | Finds recent apps, reads RAM, terminates background processes |
| `OfficeCanvas.kt` | Draws the office, workers and animations, handles taps |
| `MainActivity.kt` | Screen, permission prompt, dialog, refresh logic |

## Ideas for later

Custom launcher icon, walking-to-the-door animation, sound effects, sorting desks by
app size, a "fire everyone" button with confirmation, a home-screen widget.

## License

MIT
