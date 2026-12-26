# Island Quick Tools Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the approved expanded clock duo and eight quick tools without changing the public APK.

**Architecture:** Keep local clock state in the clock package, separate quick-tool screens and policies in the quicktools package, and connect them through an Android foreground sheet opened from the overlay or app. The existing overlay service is responsible for battery/media events and pause visibility, while storage remains on the device.

**Tech Stack:** Kotlin, Android API 29+, Compose Material 3, existing coroutine flows, Android document picker.

**Spec:** docs/superpowers/specs/2026-12-12-island-quick-tools.md

## Global Constraints
- Android minSdk 29. No background location, no external upload, no new dependencies unless necessary. Do not edit signing, public tags, theme or publish.
- Preserve the clock contrast fix, compact clock priority and existing Android timer handling.

## Units of work
- [ ] Clock duo: policy test, expanded UI, independent controls and persistence test/build.
- [ ] Calculator and checklist: test arithmetic and local list bounds; add the two tool cards.
- [ ] Parking and ticket: test local policies; use foreground permission/SAF and add both tool cards.
- [ ] Battery and sleep: test threshold/rearming and cancellation; connect existing service events and add cards.
- [ ] Pause/discretion: reproduce unbounded pause or visible private fields, implement pure policies and local state, use consistent redaction in compact and expanded rendering.
- [ ] Tools entry: non-exported sheet, enabled service shortcut, grouped quick access, and entry in Activity menu.
- [ ] Integrate on a dedicated branch; run all JVM tests plus compile app/instrumentation APKs; attempt physical verification only if a device is available. Verify remote tree before reporting.
