# Droidisland

A small collection of overlay tools for Android, built with Kotlin, Jetpack Compose and Material 3.

- **Droidbubble**: a dynamic island that wraps around your front camera — now playing, charging, ringer changes, notification heads-up with inline reply.
- **Droidbar**: a slim bar on the right edge for quick toggles and your most used apps.
- **Automations**: shortcuts with time, date and device-event triggers.
- **System tools**: brightness, night light, status bar, animation scales, per-app volume, notification filter and history.
- **App updates**: keeps track of releases of Android apps published on GitHub.

This is a rebranded copy of [Droidtools](https://github.com/Velocity081/droidtools) by Velocity081, redistributed under the MIT terms stated upstream. Package id is `com.droidisland.app`, so it installs alongside the original.

## Requirements

- Android 10 (API 29) or newer — Android 13+ for the full feature set
- **Display over other apps** (overlay)
- **Accessibility service** (edge touches, global actions, drawing over the status bar)
- **Notification access** (media session, heads-up alerts, replies)
- Optional: **Shizuku** or root for the system-settings tools and status bar control

## What leaves the device

No analytics, no crash reporting, no accounts. The app makes network requests only for:

- GitHub (`api.github.com`, `github.com`) — release checks and APK downloads
- `lrclib.net` — lyrics for the now-playing card (track title and artist)
- `open-meteo.com` — weather widget (a city name, or approximate coordinates from the timezone)

## Build

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/Android/sdk   # platform 36 + build-tools 36.0.0
./gradlew assembleRelease
```

Output: `app/build/outputs/apk/release/Droidisland-release.apk` (about 6.5 MB with R8 and resource shrinking enabled).

### Release signing

A release build reads `keystore.properties` from the repository root:

```properties
storeFile=release/droidisland-release.jks
storePassword=…
keyAlias=droidisland
keyPassword=…
```

Both the keystore and the properties file are git-ignored. Without them the release build falls back to the debug key so a fresh clone still produces an installable APK — an APK built that way must never be published, because anyone can forge an update with the debug key.

## Update integrity

Before handing a downloaded APK to the installer, the updater checks that:

- the package name is `com.droidisland.app`,
- the `versionCode` is strictly greater than the installed one (no downgrades),
- the signing certificate matches the installed app (no third-party update),
- and, when GitHub publishes one for the asset, the SHA-256 digest matches.

Update checks are cached for 24 hours (ETag + body), so the app neither hits the unauthenticated GitHub rate limit nor wakes the radio on every launch.

## Support

Droidisland is free and MIT licensed. Donations: [GitHub Sponsors](https://github.com/sponsors/RABI46).

## License

MIT — see [LICENSE](LICENSE). The file carries the copyright of the original [Droidtools](https://github.com/Velocity081/droidtools) project, which advertised MIT but shipped no license file.
