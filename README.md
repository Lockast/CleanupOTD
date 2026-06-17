# Cleanup on this day

An Android app that shows all photos and videos from your gallery taken on today's date (month + day) across all previous years, with the options to delete/rename/move them.

Open the app on June 17 and it shows every photo and video taken on June 17 in 2026, 2025, 2024, and so on, grouped by year.

---

| Screenshot 1 | Screenshot 2 | Screenshot 3 |
|:---:|:---:|:---:|
| <img src="screenshots/1.jpg" width="250"> | <img src="screenshots/2.jpg" width="250"> | <img src="screenshots/3.jpg" width="250"> |

---

## Download

Download the latest Android APK here: [Releases](../../releases/download/v1.0.0/CleanupOTD.apk).

## Device

Developed and tested on:
- **OnePlus 15** running **OxygenOS CPH2747_16.0.7.201 (EX01) / Android 16**.
- **Samsung Galaxy S20 FE 5G** running **One UI 5.1 / Android 13**.

## What you can do

- View photos full-screen with metadata (date, folder, dimensions, file size)
- Play videos via the system player
- **Long-press** any item to enter selection mode, then:
  - **Delete** selected items (Android shows a confirmation dialog)
  - **Move** to a gallery folder — picks from a dropdown list of existing folders on your phone
  - **Rename** a single item

## Permissions

| Permission | Why |
|---|---|
| Photos & Videos | Required to read your gallery |
| Notifications | Optional — for the daily reminder |

## Settings

Enable a daily reminder notification. The app only sends it if you haven't opened the app yet that day. You choose the time; the reminder fires within a few minutes of the set time (uses Android WorkManager, no exact alarm permission needed).

## How to build

```bash
# Requires JDK 17 and Android SDK with platform android-35
./gradlew assembleDebug
```

APK ends up at `app/build/outputs/apk/debug/app-debug.apk`.

## Install via ADB

1. Enable **Developer Options**: Settings → About phone → tap Build number 7 times
2. Enable **USB debugging**: Settings → System → Developer options
3. Connect your phone and run:

```bash
adb install -r dist/CleanupOnThisDay-debug.apk
```

### Notes

Vibe-coded with Claude Code. For personal use only. 
