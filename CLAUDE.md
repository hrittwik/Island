# CLAUDE.md — Island

Read `SPEC.md` (source of truth) and `PROGRESS.md` (current state) before any change.

## Conventions
- Kotlin + Jetpack Compose, minSdk 35. Package `dev.rik.island`, split by feature: `overlay/`, `notifications/`, `settings/`, `onboarding/`, `ui/`, `data/`.
- State flows one way: system callbacks → `IslandRepository` (StateFlow) → `IslandController` → Compose UI.
- Settings live in `IslandSettings` (a StateFlow over SharedPreferences). Read `IslandSettings.state`; write with `IslandSettings.update { it.copy(...) }`.
- Sizes come from `islandDimens()` only, because the overlay window and the Compose UI must agree.
- The priority order (SPEC 3.6a) lives only in `IslandController.state`. Transient items auto-collapse via `autoCollapse()`.
- Glyphs are drawn in `ui/Glyphs.kt`; time formatting and tickers live in `ui/Time.kt`.
- Mirror the existing patterns in these files before adding a new one.

## Clean code principles
- Small functions that do one thing; names that say what, so comments explain *why*, never *what*.
- No single-use wrappers, abstractions or interfaces "for later". Inline until there is a second use.
- No defensive try/catch. Catch only exceptions the platform actually throws here (`NameNotFoundException`, `PendingIntent.CanceledException`) and log them.
- No magic numbers in logic: name them, or keep them in `IslandDimens` / `IslandPrefs`.
- Immutable data classes for state; no mutable shared state outside the StateFlows.
- Delete dead code; don't comment it out.
- Change only what the current spec goal needs (no scope creep).

## Do Not
- Hardcode cutout coordinates or screen sizes.
- Request `SYSTEM_ALERT_WINDOW`, `INTERNET`, `READ_PHONE_STATE`, root or hidden APIs.
- Add foreground services, polling loops or wake locks.
- Log notification titles or text.
- Make the overlay window larger than the pill (it would block touches to the app underneath).
- Put content where the camera hole covers it.
- Show non-public notification content while the device is locked unless "Show content on lock screen" is on.
- Run animations or tickers while nothing visible changes (paused music, collapsed card).
- Let unrelated state changes (e.g. media position updates) restart a banner's auto-collapse timer.
- Call `getSystemService` (or build objects that do) in a Service's field initialisers: the context isn't attached until `onCreate`/`onServiceConnected`.
- Request phone permissions (`READ_PHONE_STATE`, `ANSWER_PHONE_CALLS`, `CALL_PHONE`): calls come from the dialer's notification.
