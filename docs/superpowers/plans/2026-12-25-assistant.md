# DroidIsland Assistant Implementation Plan

> For agentic workers: use superpowers:executing-plans; track tests independently.

**Goal:** Add the approved optional assistant without altering prior tools.
**Architecture:** A pure Java allowlist parser; Android Activity for explicit interaction, Kotlin bridge to existing island tools; optional HTTPS Gemini plus Keystore; one-shot capture service with consent and no background telemetry.
**Tech stack:** Android SDK 29–36, Java 17, Kotlin, existing Compose UI, JUnit 4.
**Spec:** docs/superpowers/specs/2026-12-25-assistant-design.md

## Global constraints
No GPL source, no arbitrary execution, no always-on microphone, no data transmission without explicit confirmation. API keys in no-backup directory encrypted with Android Keystore. No changes to existing accessibility configuration, no automatic message sending. Separate branch from v1.6.0; preserve updater, package/signing, existing preferences.

## Review focus
- Ambiguous commands, negations, multiple actions, excessive inputs: no side effects.
- Already running timer, stopwatch or Pomodoro: no accidental replacement or toggle.
- Missing permissions or handlers: show fallback, not success.
- Revoked or missing AI key, quota, network error: local mode remains available.
- Capture revoked or timed out: cleanup and do not send image without preview.

## Task 1: Local router and UI
- [x] Write JUnit assertions for AssistantCommand.parse(): typed allowlist, reject unknown/ambiguous, bounds and preserved note/message text.
- [x] Run RED, implement minimal parser, run GREEN.
- [x] Integrate AssistantActivity and Kotlin AssistantBridge: existing timer/chrono/Pomodoro, media controls, brightness and safe intents; voice on explicit mic button, local notes, picker files, calendar and draft messages; test contracts.
- [x] Add Assist quick tool and expanded island entry, no changes to existing tool order. Build and verify.

## Task 2: Optional AI
- [x] Test AssistantPolicy: strict model names, bounded prompts, proposed action requires separate user decision, no secret URL.
- [x] Implement key storage encrypted without backup and Gemini request with fixed HTTPS origin. User-visible preview/confirmation; response text only plus valid allowlisted suggestion. Handle HTTP errors/quota, cancel work.
- [x] Test parser and policy; verify APK manifest backup exclusions and absence of embedded credentials.

## Task 3: Screen assistance
- [x] Test capture state policy: only one-shot explicit permission, timeout/cancel and user preview required; no automatic sending or data persistence.
- [x] Add Android MediaProjection foreground service, one bounded still image in memory, notification and Stop action; image picker fallback. Preview then consent before Gemini. Preserve existing screen recording behavior, no accessibility expansion.
- [ ] Run full Gradle suite, build debug APK and verify signature constraints; review diff, commit and push feature branch only if tests and build are verifiable. No release without original signing key and approval.

Validation détaillée : docs/assistant-alpha-validation.md. 145 tests, 0 échec ; APK de test indépendant compilé. Aucun test physique ni appel Gemini réel.
