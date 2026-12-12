# Island

An iPhone Dynamic Island–style smart notch for the Motorola Edge 60 Fusion (works on any Android 15+ phone with a top punch-hole camera). No root required.

**Status:** Phases 1–4 (the island, notifications, music player, calls, charging and battery). See `SPEC.md` for the full plan and `PROGRESS.md` for current state.

## Build

### Option A: GitHub Actions (no Android Studio needed)
1. Push this folder to a GitHub repo.
2. The **Build debug APK** workflow runs on every push.
3. Open the run → **Artifacts** → download `island-debug-apk`.

### Option B: Android Studio
1. Open this folder in Android Studio (Ladybug or newer).
2. Wait for Gradle sync, then **Run ▶** on your phone with USB debugging on.
   - Or build from the terminal: `./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`.

## Install on the phone
1. Copy the APK to the phone and open it. Allow "Install unknown apps" for your file manager when asked.
2. Open **Island** and work through the three setup cards:
   - **Notification access** → turn Island on.
   - **Accessibility service** → Installed apps → *Island overlay* → on.
     - If the switch is greyed out (Android 15 blocks side-loaded apps), tap **App info** → **⋮** → **Allow restricted settings**, then try again.
   - **Unrestricted battery** → Allow. This stops Motorola from killing the island in the background.
3. A black pill now sits around the front camera.

## Test checklist
| # | Do this | Expect |
|---|---------|--------|
| 1 | Open Island → **Preview notification** | Pill springs into a banner: "Island … now" either side of the camera, icon, title, text |
| 2 | Wait | Banner shrinks back after the auto-collapse time (default 4 s) |
| 3 | Preview → tap the banner | Expands to a card with **Dismiss** and **Open** |
| 4 | Tap anywhere outside the card | Card collapses |
| 5 | Preview → swipe the banner sideways | Banner slides out and is dismissed |
| 6 | Long-press a banner | Haptic tick + expanded card |
| 7 | Send yourself a WhatsApp / Telegram / Gmail message | Banner shows sender photo or app icon and the message |
| 8 | Tap that banner twice | Second tap opens the chat; the notification leaves the shade |
| 9 | Swipe a real notification away on the island | It is also removed from the notification shade |
| 10 | Tap the screen beside the pill | The app underneath receives the tap (island doesn't block it) |
| 11 | Adjust width / height / position sliders | Pill updates live around the camera |
| 12 | Rotate to landscape and back | Pill repositions; no crash |
| 13 | Force-stop Island in App info, then reopen | Island returns once the services rebind |
| 14 | Play a song in Spotify or YouTube Music | Pill widens: album art left of the camera, moving waveform (album colour) right |
| 15 | Tap the music pill | Player card: art, title, artist, moving progress bar, ⏮ ⏯ ⏭ |
| 16 | Use ⏮ ⏯ ⏭ on the card | Player responds; waveform freezes when paused |
| 17 | Tap the card outside the buttons | The music app opens |
| 18 | Pause and wait 30 s | Pill returns to the small idle pill |
| 19 | Get a message while music plays | Banner replaces the music view, then music comes back |
| 20 | Lock the phone, send yourself a WhatsApp message | Banner shows only "WhatsApp" and "New notification", with no text or photo |
| 21 | Turn on "Show notification content on lock screen", repeat 20 | Full message shows |
| 22 | Turn off "Music in island" | Music view disappears; notifications still work |
| 23 | Plug in the charger | Pill shows green ⚡ "Charging" and "64%" with the battery filling up; collapses after ~3.5 s |
| 24 | Plug in, then tap the pill quickly | Card: "Wall charger · ~38 min to full" (estimate if the phone reports one), "Health: Good · 31.0 °C" |
| 25 | Unplug | "On battery" + percentage, briefly |
| 26 | Let the battery drop through 15% unplugged | Red "Low battery" alert, once |
| 27 | Have someone call you while using an app | Card: photo/initial, name, red and green buttons |
| 28 | Tap green | Call connects; pill shows a green handset and a ticking timer |
| 29 | Tap the call pill | Card with name, duration, red hang-up; hang-up ends the call |
| 30 | Get a WhatsApp message mid-call | Banner shows, then the call pill returns |
| 31 | Receive and decline a WhatsApp call | Same card and buttons work for WhatsApp |
| 32 | Turn off "Charging & battery alerts", plug in | No charging alert |

Mute or low-importance notifications, ongoing ones (downloads), media-player notifications and group summaries are intentionally ignored.

## How it works
- **Overlay:** an Accessibility Service draws a small `TYPE_ACCESSIBILITY_OVERLAY` window. It's the only public window type that reliably sits over the status bar and camera cutout. The service doesn't read screen content (`canRetrieveWindowContent=false`).
- **Placement:** the camera position is read at runtime from `WindowMetrics.displayCutout`. Nothing is hardcoded.
- **Notifications:** a `NotificationListenerService` filters what's posted and hands it to the island.
- **Calls:** read from the dialer's call notification (`CallStyle`), so the app needs no phone permissions; answer/decline/hang-up reuse the dialer's own buttons.
- **Battery:** listens to the system battery broadcast; no polling.
- **Music:** the same listener grants access to media sessions (`MediaSessionManager`), so any app using standard Android media controls works.
- **Privacy:** no internet permission, and notification text is never logged or stored.
