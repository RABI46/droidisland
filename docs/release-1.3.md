# DroidIsland 1.3 · release candidate

Version name: **1.3** · Android version code: **4**
Review and test this candidate before tagging or publishing it.

## What changed

- Carnet lagon light/dark theme and hand-drawn icons.
- Installation checks and a local test notification.
- Portable backup and restore for Droidbubble and Droidbar appearance options.
- Contextual Droidbar with favorites, per-app tools and hide rules, a read-only
  preview, and a favorite destination stored outside Android backups.
- Debug broadcast hooks removed; both overlays stay hidden on the lock screen.
- Notification history starts off, is excluded from Android backup and is
  erased when turned off. Old history from the previous default-on policy is
  not imported on upgrade. Online lyrics are opt-in and stop issuing new
  lookups when disabled.
- APK downloads use only trusted HTTPS release hosts with bounded streaming.
  Updates require the installed package, a newer version and the same signer.
  For an app not installed yet, DroidIsland opens the original GitHub release
  page rather than presenting its APK as a verified update.

## On the signing computer

1. Keep the **original** release keystore and local signing properties there.
   Never send the keystore or passwords over chat, or commit them to GitHub.
2. With Android SDK 36 and Java 17, run:
   `./gradlew --no-configuration-cache :app:testDebugUnitTest :app:assembleRelease`.
3. Verify with `apksigner verify --verbose --print-certs` against the generated
   release APK. Expected signer certificate SHA-256:
   `9bdb8683d2d6122b005330bc000dafa8f6f933135568f0ba004104b35bfb396e`.
   Confirm package `com.droidisland.app`, version code **4**,
   and test updating an existing **1.2** installation without reinstalling.
4. Only after these checks, publish the signed artifact as **Droidisland.apk**
   on the **v1.3** GitHub release and include its file SHA-256 in the release notes.
   Do not tag or publish a debug-signed or unsigned APK as an update.

If the original key is unavailable, Android will not install a differently
signed APK over 1.2. Do not recover or rotate through guesswork or ask users
to uninstall without a deliberate migration plan.
