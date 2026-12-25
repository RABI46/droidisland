# Multi-activités — Implementation Plan

> Use superpowers:executing-plans and test-driven-development; independent feature modules may be developed in separate clones.

Goal: four compact activities and a fully scrollable set of actual active activities.
Architecture: bounded compact layout with camera exclusion, stable identities in the expanded activity list, reuse existing card controls. Distinct local progress, charge, personalization and clock modules on the stable base.
Spec: docs/superpowers/specs/2026-12-25-multi-activities-design.md

## Constraints
Android 10+, no AI, no new permission or data sent away, previous modes and discreet behavior remain. Branch feature/multi-activities-v1.7 only.
## Tasks
- [ ] Add and test width-aware compact capacity, overflow count and priority sorting.
- [ ] Implement compact row for 3+ activities and bounded expanded scrolling with stable identities.
- [ ] Integrate independent notification progress, telemetry, personalization and clock persistence; verify legacy visual modes.
- [ ] Review, run full unit test/build, verify APK and commit/push feature branch.
