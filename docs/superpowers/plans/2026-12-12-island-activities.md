# Island Activities Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the four approved Island Activities without replacing existing activity behavior.

**Architecture:** Keep new clock state separate from notification-derived timers, use elapsed time for durations and wall time only for the next Android alarm. Extend the existing Compose settings/overlay and battery/alarm readers rather than adding privileged services.

**Tech Stack:** Kotlin, Android SDK, Jetpack Compose, existing DataStore/repository, JUnit and Compose UI tests.

**Spec:** docs/superpowers/specs/2026-12-12-island-activities-design.md

## Global Constraints
- Feature branch from signed 1.4.0 commit `1ae155a68f720eb2781585b8fc46557a291d7a7f`; no release or changes to stable branch.
- No new permissions or dependencies; keep existing lock-screen policy and relative order of the 13 current reorderable activities.
- Reuse the app’s design and localizable resources, including French. Never reset existing settings.
- List and app activity share state; no continuous second-by-second background UI work while the screen is off.

## Review Focus
1. Local and external timers overlap: commands are scoped to only the displayed timer.
2. Pause/resume, wall-clock changes, and screen sleep don’t corrupt elapsed durations.
3. Unknown battery values or starting mid-charge never claims an observed plug-in event.
4. An alarm that is past, removed or more than 12 hours away is not shown.
5. The feature branch leaves legacy switches, display defaults and priority order intact.

### 1. Chrono à tours
- [ ] Write JUnit tests for pause/resume and marking consecutive laps, including elapsed values 5000 and 9000 ms and interval results 5000 and 4000 ms. Assert pause adds no time, reset clears laps, and disabled chrono stays out of the island.
- [ ] Run tests against base and verify they fail for the missing behavior.
- [ ] Add a focused monotonic stopwatch model/controller under `island/`, inject elapsed milliseconds into model operations, and wire it into a new row under `ui/main/MainScreen.kt`, an independent priority in `model/IslandEvent.kt` and compact/expanded slots in `island/IslandView.kt`. Append the new option in `model/IslandSettings.kt`; preserve stored order and add persistent switch via `data/SettingsRepository.kt` if needed.
- [ ] Verify user can start from settings, mark tours from the expanded bubble, and view total and split times before a deliberate reset. Check dual/compact layout and no visibility on lock screen.
- [ ] Run targeted tests and commit the chrono.

### 2. Minuteur
- [ ] Write tests: presets convert to 60000, 300000 and 600000 ms; custom zero/invalid duration is rejected; restart uses the last valid duration; pause/no wall-clock dependence; local cancel never invokes the notification timer’s callback.
- [ ] Run tests to observe the expected failures.
- [ ] Add local timer model/controller under `island/` and preset/custom/restart controls to the Minuteurs section. Keep `service/NotificationReceiverService.kt` callbacks and tracked state separate. Select and render the control target explicitly in `IslandView.kt`; retain existing external timer behavior and signal local completion through existing app capabilities only.
- [ ] Verify simultaneous external/local timer controls are routed correctly, and ticking resumes with the correct remaining value after screen sleep. Test custom input at large font size and with TalkBack labels. Commit.

### 3. Suivi de charge
- [ ] Write tests for recorded start at 42%, update to 68%, 18 minutes elapsed; null start on startup mid-session; repeated samples preserve the starting sample; disconnect clears it; unknown input never emits a fabricated measurement.
- [ ] Run tests to observe expected failures.
- [ ] Use a focused charging session model with nullable observed fields and elapsed realtime; wire to the existing battery receiver in `service/IslandOverlayService.kt`, charging state in `island/IslandStateManager.kt` and expanded charging UI in `island/IslandView.kt`. Preserve existing wattage and compact display. Until actual connection is observed, do not claim a plug-in time.
- [ ] Verify charge/unplug/replug and resume; run tests and commit.

### 4. Compteur de réveil
- [ ] Write tests for a target 7 h 25 min away, missing/elapsed/>12 h alarm, existing default compact time, and the optional compact countdown. Include a clock/timezone change test for using the actual new trigger and formatting system local time only for the clock display.
- [ ] Run tests to observe expected failures.
- [ ] Reuse `PersistentWidgetTelemetryManager.checkNextAlarm`, localize raw hours/minutes at the rendering boundary, add a persisted compact-display switch with the existing default, and show both representations on expansion. Do not write to Android alarms.
- [ ] Run targeted tests and commit.

### Integration
- [ ] Run `gradle :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest`. Run relevant instrumentation on an emulator if available and state clearly if physical Galaxy A14 has not been tested.
- [ ] Verify manifest permissions unchanged, check branch diff and resources, push the feature branch only. Report exact test counts and what remains unverified. No release without a separate user request.

## Implementation rulings
- The three clock displays share the existing Timer slot. Detected timers have precedence, then the local countdown, then the stopwatch. The two local tools remain separate and controllable from the app. This prevents existing priority/custom-order regressions and keeps existing timer commands scoped.
- The active local session is process-local; only the last duration and the alarm display preference are saved across restarts. The local timer shows completion visually; it does not schedule an Android wake-up alarm.
- Charge observations are limited to what the app actually sees. If it starts mid-charge, it shows observation time, not an asserted plug-in time.
