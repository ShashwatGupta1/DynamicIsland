# Dynamic Island for Android: status and handoff

Target: Motorola Edge 50 Fusion, Android 16, Kotlin + Jetpack Compose. Package `com.shashwat.island`.

## IMPORTANT: this has never been compiled or run
It was written in a sandbox with no Android SDK and no access to Google/Maven hosts, so there is **no APK yet** and
nothing has been tested on a device. Expect a handful of compile errors on the first build. Fix them from the log.

## Review pass (static, no compiler available)
Read every file for compile and runtime errors and fixed: overlay swallowing touches when idle (now NOT_TOUCHABLE when
nothing is shown), inline-reply keyboard not working in a non-focusable window, `IslandBus.activities` creating a new
flow on every read, Permissions button doing nothing once all were granted, per-frame settings reads in the brightness
view, and an unneeded READ_PHONE_STATE permission. Braces/parens balanced in all files and XML validated.
Still unverified: actual compilation (icon names, API signatures) and all runtime behaviour on the device.

## How to get the APK
1. Create a GitHub repo and push this folder (the `.github/workflows/build-apk.yml` file must be included).
2. Open the repo's **Actions** tab, run **Build APK** (it also runs on every push).
3. When it finishes, download the `DynamicIsland-apk` artifact, unzip, and install the `.apk` on the phone
   (allow "install unknown apps" for your browser/files app).
4. If the build fails, open the failed step's log and paste the errors into Claude (see the prompt below).

Alternative: open the folder in Android Studio (Ladybug or newer, JDK 17) and run `assembleRelease`.
The release build is signed with the debug key so it installs directly.

## What is written (source complete for these)
- Build: Gradle KTS, AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2024.10.01, Room + KSP, DataStore, WorkManager dep. CI workflow.
- Manifest with all permissions: overlay, notification listener, accessibility, post-notifications, battery-optimisation
  exemption, write-settings, Bluetooth connect, microphone (optional), foreground service.
- Permission onboarding screen with live granted/not-granted state and per-permission grant buttons.
- Overlay service: foreground service, TYPE_APPLICATION_OVERLAY window with Compose, lifecycle owners, portrait/landscape
  position, resize-after-collapse so the window never blocks touches, boot start.
- Pill: compact/expanded morph (spring / smooth / snappy, speed setting), tap = expand, long-press = open source app,
  swipe left/right = switch activity, swipe down/up = expand/collapse, priority sorting, multiple concurrent activities.
- Animation engine: visualizer bars, waveform, ring pulse, progress ring, sun animation, delivery scooter.
- System events: Wi-Fi, Bluetooth, airplane, battery saver, ringer, volume, brightness, flashlight, charging, battery
  level/full/low, USB, NFC, hotspot (best effort), location on/off, VPN, internet lost/restored, headphones, camera in use,
  mic in use, clipboard (best effort), unlock.
- Volume and brightness with real sliders in the expanded pill (brightness needs "Modify system settings").
- Control centre tiles showing real state; tap performs the allowed action or opens the right system panel.
- Media: any MediaSession (Spotify, YouTube Music, others) with art, title, artist, progress, play/pause/next/previous.
- Timers: multiple countdowns, stopwatch, laps, pause/resume/reset, completion alert; uses elapsedRealtime.
- Delivery tracking for Blinkit, Zepto, Swiggy, Zomato, Amazon, Flipkart, Uber, Ola. Stage comes only from notification
  text; if no stage is recognised, no progress is shown.
- Universal notifications: app icon, sender, preview, count per app, large icon, dismiss, open, inline reply, calls
  (incoming/ongoing/ended), download and install progress, privacy options (hide content / hide previews).
- Settings: enable toggle, live preview, size/position/radius/animation/colour/glass/border/glow/icon/text size,
  built-in presets and saved custom themes (Room), per-category event toggles, privacy, test button, reset.

## Android limits (not bugs)
- Cannot toggle Wi-Fi, mobile data, hotspot, airplane mode or battery saver directly (blocked since Android 10).
  Tiles open the matching system panel instead. Hotspot and mobile-data state may show "open" when unreadable.
- Fingerprint vs face unlock cannot be detected by apps. The island shows a generic "Unlocked" on screen unlock.
- GPS/location *usage by other apps* is not exposed; only location on/off is shown. Camera and mic "in use" use public
  callbacks and may also fire for the system itself.
- Screenshot and screen-recording detection reads the system notification wording; it may need tweaking for Motorola's
  text/packages (see `IslandNotificationListener`).
- Clipboard change callbacks are restricted in the background on Android 10+; may not fire.
- App-install progress comes from installer/Play Store notifications; it only shows when those expose progress.
- Music visualizer is animated from playback state, not real audio (real capture is blocked/needs mic and is unreliable).
- Sideloaded apps may have Accessibility / Notification access greyed out: App info > menu > Allow restricted settings.

## Not done / next
1. **Get a first successful build and fix compile errors** (most important).
2. Test everything on the Edge 50 Fusion; tune overlay position around the punch-hole camera.
3. Launcher icon (currently a system drawable) and app theme polish.
4. Control-centre tiles for brightness/volume sliders inside the grid (sliders exist in their own views only).
5. WorkManager is a dependency but no worker exists yet (nothing needed deferring so far).
6. Persist timers across process death (currently in memory; the foreground service keeps them alive in normal use).
7. Per-app notification blocklist UI (the setting exists in DataStore, no screen yet).
8. Dedicated per-notification-type animations (currently one card style plus per-event animations).
9. Fine-tune delivery regexes against real Indian-app notification texts.
10. Verify blur: real background blur is not possible for overlays without a blur-behind flag; "glass" is a tint/gradient.

## Prompt to continue (paste into a new Claude chat with this project's files)

> I'm building an Android "Dynamic Island" app (Kotlin, Compose, package com.shashwat.island) for a Motorola Edge 50 Fusion on
> Android 16. The full source is attached and HANDOFF.md describes what exists. It has never been compiled. First, fix the
> build errors from this GitHub Actions log: [paste log]. Then work through the "Not done / next" list in HANDOFF.md in order,
> giving me complete, working files each time. Don't fake features. If Android blocks something, document it and use the
> closest legitimate alternative.
