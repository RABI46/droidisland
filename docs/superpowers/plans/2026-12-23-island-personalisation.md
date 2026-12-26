# Island personalisation Implementation Plan

**Goal:** Add the five approved feature improvements while preserving v1.5.1.
**Architecture:** Extend existing Kotlin/Compose screens and state; use pure policy functions and bounded, allowlisted persistence. Independent worktrees; integrate tests before pushing a dedicated branch.
**Tech Stack:** Kotlin, Gradle, Jetpack Compose, JUnit, DataStore/SAF.
**Spec:** docs/superpowers/specs/2026-12-23-island-personalisation-design.md

- [ ] Toolbox: policy tests for deterministic ordering, old saved preferences, active indicators; wire QuickToolsActivity and activity panel; persistent configuration.
- [ ] Pomodoro: pure monotonic-time state tests including pause and phase transition; wire the actual quick tool and status labels.
- [ ] Animations: profile tests proving distinct valid curves and defaults; apply to island transitions through existing persisted fields.
- [ ] Calibration: test clamp/detection/manual fallback, geometry and reset; use existing dimensions settings.
- [ ] Backup: malformed, oversized, legacy and round-trip tests; SAF save/open, preview, confirm before applying; only selected safe appearance values.
- [ ] Integrate, inspect diff and all new UI routes, run testDebugUnitTest and assembleDebug, confirm no added permissions. Document release/physical-device test limitations; commit and push feature branch.
