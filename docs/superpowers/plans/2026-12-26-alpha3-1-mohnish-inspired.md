# Alpha 3.1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: use superpowers:subagent-driven-development or superpowers:executing-plans.

**Goal:** Add real system alerts, scoped local tools, and a distinct visual theme to existing Alpha 3.
**Architecture:** Keep existing activity and overlay routing; separate alert detection/rendering and tool cards. Implement each independently and integrate via existing toolbox.
**Tech Stack:** Kotlin/Compose, Android platform APIs, offline QR decoder.
**Spec:** docs/superpowers/specs/2026-12-26-alpha3-1-mohnish-inspired.md

## Global constraints
- Private Alpha 3 derivative; never remote push.
- No raw SMS/payment detection; no external user services; camera permission on demand.
- Preserve current media/phone, dimensions, timers, four separate bubbles; Android API 29–36.
- Real data only; no fabricated status, no auto-launch for notifications.

## Review focus
- Duplicate bluetooth profile transitions; denied permission or unknown battery; transient event while four cards occupied.
- Airplane updates when overlay idle/1px; volume readback and low level crossing; lock state and receiver cleanup.
- Scanner denial, invalid input and no image export; library path traversal and oversized imports; drawing cancel.
- Past/date boundary; permission revoked while settings open; original themes preserved.

## Tasks
1. System alert module: policy tests for dedupe/expiry and threshold crossing, bounded sender callbacks and permission UX, overlay state and rendering, alerts list duration/preview, service cleanup. Preserve Alpha 3 slots.
2. Offline QR and document tool: new QuickScannerCard() Composable, request camera only when user chooses scanning, real local decoding, save selected scans to common local library; tests for validation.
3. Local library and drawing: new QuickLocalLibraryCard(), QuickDrawingCard(), shared file store with safe name and size limits and access to saved scans; offline only, export via SAF; tests.
4. Date countdown, volume/brightness: new QuickDateCountdownCard() and QuickDeviceSlidersCard(); future date validation, persisted deadline, correct permission/readback, state in active tools; tests.
5. Theme: native common theme selector and palette with light/AMOLED/lagoon defaults preserving prior overlay designs, grouped controls and accessible contrast. Tests.
6. Integration: QuickTool enum, routes and localized labels; manifest permission camera; offline dependency; version independent .alpha31test; review diff, run unit tests, assemble debug, verify signature, APK and manifest; retain private patch, deliver private APK only.
