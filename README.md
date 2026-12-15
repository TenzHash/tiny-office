<p align="center"><img src="docs/logo.png" width="160" alt="Tiny Office logo"></p>

# Tiny Office

A pixel-art office game that is secretly a RAM cleaner for Android.
Each app you used recently becomes a tiny worker at a desk, typing at a monitor that
shows the app's icon. Tap a worker to **send them home**: they walk out the door and
Android ends that app's background process to free up RAM.

![Art preview](docs/preview.png)

*The preview above is rendered from the game's sprite data, not a phone screenshot.*

- Recently used apps (last 10 min) are **working**; older ones are **napping** (Zzz).
- A segmented RAM bar at the top works like a health bar: green, yellow, red.
- All art is drawn in code from small sprite maps. There are no image assets, and the
  launcher icon is a vector. Everything is original pixel art made for this project.
- Written in Kotlin with Jetpack Compose.

## Build

Open the folder in **Android Studio** (a recent stable release; AGP 9.5 needs JDK 17+) and press Run.
Or from the command line, with the Android SDK installed:

```
gradle wrapper --gradle-version 9.6.0   # once, generates ./gradlew
./gradlew assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug/`.
Pushing to GitHub also builds it automatically: see **Actions → Build APK → Artifacts**.

## First run

The app needs **Usage access** to know which apps you used recently. Tap
*Grant access*, find *Tiny Office* in the list and switch it on.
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
| `OfficeCanvas.kt` | Draws the pixel office, desks, workers and animations, handles taps |
| `PixelArt.kt` | Turns sprite maps into crisp bitmaps, picks each worker's look from the app name |
| `Sprites.kt` | Generated sprite data (characters, furniture, props) |
| `PixelUi.kt` | Game-style panels, buttons, RAM bar and HUD |
| `MainActivity.kt` | Screen, permission prompt, dialog, refresh logic |

## Changing the art

Sprites live as text maps in `Sprites.kt` (one character per pixel, with a palette).
That file is generated, so edit the maps in your own tooling or tweak them by hand;
each letter maps to a color in `DECOR_PALETTE` or `WORKER_FIXED`.

## License

MIT
