# SPEC — Island: Dynamic Island–style smart notch for Motorola Edge 60 Fusion

The spec is the source of truth. When the app misses, fix this file first, then the code.

## 1. Goal
Turn the front-camera punch-hole into an interactive activity hub, inspired by iPhone's Dynamic Island. A black OLED pill wraps the camera. It morphs to show notifications, music, calls, charging, timers and connectivity without interrupting the app underneath.

**Why:** Android/Hello UI has nothing like it. The pill should feel premium and fluid while staying light on battery.

## 2. Context
- Device: Motorola Edge 60 Fusion, Hello UI on Android 15+. It has a centred punch-hole, a high-refresh pOLED display and gesture navigation.
- Third-party apps get no status-bar hook, so the island is an overlay window.
- The cutout is **never hardcoded**. It is read at runtime from `WindowMetrics.windowInsets.displayCutout`. Without a top cutout, the island is centred in the status bar.
- Stack: Kotlin, Jetpack Compose, Material 3, Coroutines/Flow, NotificationListenerService, MediaSession APIs and WindowManager.
  - Python/FastAPI doesn't fit: system overlays require native code.

## 3. Requirements

### 3.1 Island core (Phase 1)
- The pill is positioned around the cutout and follows rotation and configuration changes.
- Black pill with a subtle border when expanded. Spring animations morph width, height and corner radius.
- Animation states:
  - **Compact:** a small pill around the camera.
  - **Notification:** a brief banner.
  - **Expanded:** a detailed, interactive card.
  - **Persistent:** music, timer or call.
  - **Transition:** morphing between the states above.
- Content never sits under the camera. The top row of the banner splits left and right of the hole.
- The overlay window is only as big as the pill, so touches outside it reach the underlying app.

### 3.2 Interaction
- Tap expands the island. Tapping an expanded card opens the source app.
- Long press shows extra controls, with haptic feedback.
- A tap outside the island collapses it.
- A horizontal swipe dismisses a notification.
- Temporary banners auto-collapse after a configurable time. Ongoing activities stay.

### 3.3 Notifications (Phase 2)
- Shows the app icon (or the sender's photo), the app name, the title and a preview. Works with any app, including WhatsApp, Messenger, Gmail and Telegram.
- Skips: this app's own notifications, ongoing notifications, group summaries, low-importance or silent notifications, and repeat alerts flagged `only-alert-once`.
- Swipe dismisses the notification from the shade (`cancelNotification`). Opening it fires its `contentIntent` and also clears it if the notification is auto-cancel.
- **Sensitive content:** a notification that looks like a verification code (OTP, "verification code", a standalone code near the word "code"/"otp"/"password") or a financial alert (CVV, account/card number, debited/credited, balance) never reaches the island — it stays in the shade only. This isn't lock-screen redaction; it's dropped regardless of lock state.
- **Lock-screen privacy:** while the phone is locked, a notification that isn't marked public shows only the app name and "New notification", with no sender photo and no text. A setting "Show content on lock screen" (default **off**) turns this off.

### 3.4 Music (Phase 3)
- Data comes from `MediaSessionManager.getActiveSessions` with the notification-listener component. Works with Spotify, YouTube Music and any other app that uses MediaSession.
- **Which session:** the one currently playing; otherwise the last one followed, while it exists; otherwise the top session.
- **Compact (persistent):** album art left of the camera; animated waveform right of it, tinted with the album art's accent colour. The waveform is static when paused.
- **Expanded (tap or long press):** art, title, artist, live progress bar with elapsed and remaining time (hidden for live streams), previous / play-pause / next, and a subtle accent-gradient background.
  - Tapping the card itself, outside the buttons, opens the player app.
- **When it shows:** while playing; after a pause it stays for 30 seconds so the user can resume, then returns to idle.
- **Priority:** a notification banner temporarily replaces the music view; when the banner collapses, the music view returns.
- **Battery:** the waveform animates only while playing. The progress bar updates only while the card is expanded and playing (every 500 ms).
- **Setting:** "Music in island" toggle (default on).

### 3.5 Calls (Phase 4)
- **Source:** the dialer's call notification, with no phone permissions.
  - With `Notification.CallStyle` (Google Phone, which Motorola ships, and WhatsApp): caller from `EXTRA_CALL_PERSON`, type from `EXTRA_CALL_TYPE`, and the answer/decline/hang-up `PendingIntent`s.
  - Fallback for other `CATEGORY_CALL` notifications: the title is the caller; a full-screen intent means incoming; no quick actions.
- **Incoming:** a banner-sized card. Left of the camera: "Incoming call"; right: the calling app. Below: photo, name, a red decline button and a green answer button. No auto-collapse. Tapping the card opens the dialer.
- **Ongoing:** a wide compact pill with a green handset left of the camera and a live duration (from the chronometer) right of it, ticking every second while visible.
  - Tap → card with photo, name, duration and a red hang-up button. Tapping the card opens the dialer.
- **Ends** when the call notification is removed.
- **No call-security bypass:** no `READ_PHONE_STATE`, `ANSWER_PHONE_CALLS` or `CALL_PHONE`.

### 3.6 Charging and battery (Phase 4)
- **Source:** `ACTION_BATTERY_CHANGED` only (event-driven). Events come from transitions between consecutive updates; the first update after start is silent.
- **Alerts:** each shows a wide compact pill for 3.5 s, then collapses. Tap to expand; collapsing restarts the timer.
  - **Plugged in:** green bolt + "Charging" left of the camera; percentage and a battery glyph right of it. The glyph's fill animates up to the current level.
  - **Unplugged:** "On battery" + percentage.
  - **Low battery:** red, when the level drops to 15% or 5% while unplugged (once per crossing).
- **Expanded card (live):** large battery glyph and percentage.
  - Status: charging type (wall / USB / wireless / dock), estimated time to full from `BatteryManager.computeChargeTimeRemaining()` when the device reports one, or "Fully charged".
  - Health (from public `EXTRA_HEALTH`) and temperature.
- **Setting:** "Charging & battery alerts" (default on).

### 3.6a Priority (highest first)
1. Incoming call
2. Notification banner
3. Battery alert
4. Ongoing call
5. Music
6. Idle

A higher item temporarily covers a lower one; the lower one returns when it ends. Auto-collapse timers only run while their item is on screen.

### 3.7 Timer and stopwatch (Phase 5)
- Mirrors the Clock app's timers and stopwatches from their chronometer notifications: live countdown and a progress ring.
- Built-in quick timer and stopwatch, started from the island's long-press menu.

### 3.8 Connectivity (Phase 5)
Short indicators for:
- Bluetooth and earbuds connected (needs the `BLUETOOTH_CONNECT` runtime permission)
- Wi-Fi connected or lost (`ConnectivityManager` callback)
- Do Not Disturb on or off (`ACTION_INTERRUPTION_FILTER_CHANGED`)
- Hotspot: best effort only. Android has no public hotspot-state API, so this is dropped if no public signal exists.

### 3.9 Settings (Phase 6; core sliders ship in the MVP)
- Enable the island; animation speed; island width and height; horizontal and vertical offset; auto-collapse duration; preview mode. **These ship in the MVP.**
- Music toggle; show content on lock screen. **Phase 3.**
- Charging & battery alerts toggle. **Phase 4.**
- Notification app selection; theme selection. **Phase 6.**

### 3.10 Onboarding
A permission checklist that refreshes on resume:
1. Notification access
2. Accessibility service (with the Android 15 "Allow restricted settings" hint for side-loaded APKs)
3. Unrestricted battery (recommended on Motorola)

## 4. Constraints (anti-spec)
- **Overlay type.** Use an Accessibility-service overlay (`TYPE_ACCESSIBILITY_OVERLAY`). Don't use `SYSTEM_ALERT_WINDOW`: a normal overlay can't sit over the status bar and cutout reliably, so it isn't needed.
- **No root, no bootloader unlock, no custom ROM, no hidden or private APIs.**
- **No `INTERNET` permission.** Notification content is never logged or stored, and private content isn't shown on the lock screen unless the user opts in.
- **No new icon libraries.** Media control glyphs are drawn with Canvas.
- **Lightweight.** No foreground service and no polling. Everything is event-driven from system callbacks, and the idle state does no work.
- **Hide when appropriate.** The island must not cover the keyboard or system dialogs. It hides in fullscreen video and games (Phase 7).
- **Recovery.** The app recovers after process death: the system rebinds both services and settings reload from disk.

## 5. Examples (what success looks like)
1. **First run.** Fresh install → onboarding shows three items → all three granted → a black pill appears around the camera.
2. **Notification.** A WhatsApp message arrives → the pill springs into a banner: "WhatsApp … now" either side of the camera, sender photo, name and text. It shrinks back after 4 seconds. Tap → card. Tap again → WhatsApp opens. Swipe → the notification is gone from the shade too.
3. **Preview.** "Preview notification" in settings shows a sample banner, so position and size can be tuned without waiting for a real message.
4. **Music.** Spotify playing → compact pill shows art and waveform. Tap → full player with working controls.
5. **Charging.** Plug in → pill shows "⚡ Charging" and "64% 🔋" with the fill rising, collapsing after 3.5 seconds. Tap during it → card with "Wall charger · ~38 min to full", "Health: Good · 31 °C".
6. **Call.** A call arrives while browsing → card with caller photo, name, red and green buttons; tap green → call connects, the pill becomes "📞 0:01" and keeps ticking. A WhatsApp message during the call shows its banner, then the call pill returns.

## 6. Phases
1. Floating island and animations — **MVP**
2. Notification integration — **MVP**
3. Music player
4. Charging, battery and calls
5. Timer and connectivity
6. Settings and customisation
7. Performance, fullscreen hiding and testing

Each phase follows: load spec → implement goal by goal → review against the goals → test on the device or emulator → explain the changes. Status is tracked in `PROGRESS.md`.

## 7. Deliverables
- Android Studio project with Gradle (Kotlin DSL) and the wrapper
- Manifest and permission onboarding
- README with install and testing steps
- GitHub Actions workflow that builds the debug APK

## 8. Open questions
- **Timer (3.7):** is mirroring the Clock app enough, or is the built-in quick timer wanted too? Both are currently specced.
- **Distribution:** side-loaded APK only, or Play Store later? The Play Store would change the battery-exemption and accessibility-use declarations.
