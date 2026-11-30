# Droidisland

A small collection of overlay tools for Android, built with Kotlin, Jetpack Compose and Material 3.

- **Droidbubble**: a dynamic island that wraps around your front camera — now playing, charging, ringer changes, notification heads-up with inline reply.
- **Droidbar**: a slim bar on the right edge for quick toggles and your most used apps.
- **Automations**: shortcuts with time, date and device-event triggers.
- **System tools**: brightness, night light, status bar, animation scales, per-app volume, notification filter and history.
- **App updates**: keeps track of releases of Android apps published on GitHub.

This is a rebranded copy of [Droidtools](https://github.com/Velocity081/droidtools) by Velocity081, redistributed under the MIT terms stated upstream. Package id is `com.droidisland.app`, so it installs alongside the original.

## Requirements

- Android 13 or newer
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
./gradlew assembleRelease                   # signed with the debug key, installable
```

Output: `app/build/outputs/apk/release/Droidisland-release.apk`.

## License

MIT — see [LICENSE](LICENSE). The file carries the copyright of the original [Droidtools](https://github.com/Velocity081/droidtools) project, which advertised MIT but shipped no license file.
