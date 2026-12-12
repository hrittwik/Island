# PROGRESS

## Status
Phases 1–4 code written (island, notifications, music, calls, charging and battery). **Not yet compiled or run on a device**: the workspace that wrote it had no Android SDK access. First CI build and on-device check pending.

## Goals — Phase 1 (island core)
- [x] Cutout detection from WindowMetrics, with a status-bar fallback
- [x] Accessibility overlay window that wraps the pill and is centred on the cutout
- [x] Spring morph of width, height and corners: compact ↔ banner ↔ expanded
- [x] Tap, long press, tap outside and swipe-to-dismiss
- [x] Recompute position on rotation and config change
- [ ] Verified on Edge 60 Fusion

## Goals — Phase 2 (notifications)
- [x] NotificationListenerService with filtering (own app, ongoing, summary, low importance, alert-once)
- [x] Banner: app name/time on either side of the camera, icon, title, text; expanded card with Open and Dismiss
- [x] Auto-collapse (configurable); open contentIntent; dismiss from shade
- [x] Onboarding checklist and MVP settings sliders; preview mode
- [ ] Verified with WhatsApp, Messenger, Gmail and Telegram

## Goals — Phase 3 (music) and review fixes
- [x] MediaSessionTracker: follows the playing session, else the last followed one, else the top one; art scaled once per artwork with a palette accent
- [x] Compact music pill (art + accent waveform beside the camera); expanded player with progress and Canvas-drawn controls; tap the card to open the player
- [x] 30 s grace after pause; "Music in island" toggle; banners take priority and the music view returns afterwards
- [x] Fix: lock-screen redaction of non-public notifications (+ opt-in setting)
- [x] Fix: media position updates no longer restart the banner auto-collapse timer
- [x] Fix: paused players' dismissible media notifications no longer pop banners
- [x] Fix: expansion is tracked per activity (notification key / media), not as one global flag
- [x] Fix: OTP/verification-code and financial-alert notifications are dropped before reaching the island (not shown even unlocked)
- [ ] Verified with Spotify and YouTube Music on the Edge 60 Fusion

## Goals — Phase 4 (calls, charging, battery)
- [x] BatteryMonitor: ACTION_BATTERY_CHANGED transitions → plugged / unplugged / low (15%, 5%) alerts; silent first update
- [x] Battery alert pill (3.5 s, rising fill on plug-in) and live expanded card (source, time to full, health, temperature)
- [x] Call parsing from CallStyle (person, answer/decline/hang-up) with CATEGORY_CALL fallback, no phone permissions
- [x] Incoming call card with answer/decline; ongoing compact timer; expanded card with hang-up
- [x] Priority order (SPEC 3.6a) and a shared autoCollapse() for banners and battery alerts
- [x] "Charging & battery alerts" setting
- [ ] Verified on device: Google Phone and WhatsApp calls, wall/USB charging, low-battery crossing

## Notes
- Landscape: no top cutout, so the pill falls back to centring in the status bar. Decide in Phase 7 whether to hide it instead.
- Fullscreen hiding is deferred to Phase 7.

## History
- 2026-11-24: Sensitive-content filter added (OTP/verification codes, financial alerts never reach the island).
- 2026-11-24: Phase 4 (calls, charging, battery) added.
- 2026-11-24: Phase 3 (music) added; MVP review fixes (lock-screen privacy, banner timer, media-notification filter).
- 2026-11-24: Spec merged with Rik's full requirements; MVP (Phases 1–2) scaffolded.
