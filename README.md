# Droidisland

A small collection of overlay tools for Android, built with Kotlin, Jetpack Compose and Material 3.

- **Droidbubble**: a dynamic island that wraps around your front camera — now playing, charging, ringer changes, notification heads-up with inline reply.
- **Droidbar**: a slim bar on the right edge for quick toggles and your most used apps.
- **Automations**: shortcuts with time, date and device-event triggers.
- **System tools**: brightness, night light, status bar, animation scales, per-app volume, notification filter and history.
- **App updates**: keeps track of releases of Android apps published on GitHub.

Package id is `com.droidisland.app`.

## DroidIsland 1.7.0-alpha1 — essai multi-activités

- Jusqu’à quatre activités compactes, adaptées à la largeur, et liste défilante avec cartes de contrôle; les appels restent prioritaires.
- Colis, GPS et téléchargements suivis via les notifications Android compatibles. Aucun service externe ni suivi de colis indépendant des notifications.
- Charge : mesures réelles, courbe de la session et estimation si Android la fournit ou si les observations suffisent.
- Notifications personnalisées par application : couleur, style, vitesse, durée (y compris les pop-ups) et vibration facultative.
- Chrono, minuteur et Pomodoro restaurés après arrêt du processus, en pause après redémarrage non vérifiable; aucune alarme rejouée.
- Aucune nouvelle permission, aucun assistant IA. APK de test distincte, non destinée à remplacer la version stable signée.

## DroidIsland 1.6.0

Sur la base de DroidIsland 1.5.1, cette version ajoute cinq évolutions :

- **Outils rapides** : personnaliser l’ordre et la visibilité ; les outils actifs restent accessibles. Appui long sur l’îlot au repos, ou bouton Outils rapides dans l’îlot déployé.
- **Pomodoro** : sessions travail/pause, trois préréglages et durées personnalisables, cycles, pause/reprise et remise à zéro. Le temps est calculé localement tant que le processus reste vivant ; pas d’alarme exacte garantie ni de session restaurée après arrêt du processus.
- **Animations** : Fluide, Rapide et Rebond ; réglage manuel des courbes et de la vitesse toujours possible.
- **Calibrage caméra** : aperçu, détection lorsque le système fournit la découpe, ajustement à 1 dp, annulation et réinitialisation.
- **Sauvegarde des réglages visuels** : export JSON v2 avec les courbes d’animation, import de l’ancien format texte et confirmation de restauration. Pas de sauvegarde des notifications, des données des outils ou des permissions.

Aucune permission Android supplémentaire, aucune lecture de SMS ni traitement de paiements ajoutés.

## Requirements

- Android 10 (API 29) or newer — Android 13+ for the full feature set
- **Display over other apps** (overlay)
- **Accessibility service** (edge touches, global actions, drawing over the status bar)
- **Notification access** (media session, heads-up alerts, replies)
- Optional: **Shizuku** or root for the system-settings tools and status bar control

## What leaves the device

No analytics, no crash reporting, no accounts. The app makes network requests only for:

- GitHub (`api.github.com`, `github.com`) — release checks and APK downloads
- `lrclib.net` — optional lyrics for the now-playing card (track title, artist and duration)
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

Both the keystore and the properties file are git-ignored. A release build fails
if the original release key is unavailable or its certificate differs from
the one used for the published 1.2 APK. Use `assembleDebug` for local work
without publication credentials. See [the 1.3 signing and release checklist](docs/release-1.3.md).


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

MIT — see [LICENSE](LICENSE). The file keeps the copyright notices it inherited, as the MIT terms require.
