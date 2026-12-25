# Droidisland

A small collection of overlay tools for Android, built with Kotlin, Jetpack Compose and Material 3.

- **Droidbubble**: a dynamic island that wraps around your front camera — now playing, charging, ringer changes, notification heads-up with inline reply.
- **Droidbar**: a slim bar on the right edge for quick toggles and your most used apps.
- **Automations**: shortcuts with time, date and device-event triggers.
- **System tools**: brightness, night light, status bar, animation scales, per-app volume, notification filter and history.
- **App updates**: keeps track of releases of Android apps published on GitHub.

Package id is `com.droidisland.app`.

## DroidIsland 1.7.0-alpha1 — Assistant (experimental)

L’assistant est accessible dans l’îlot déployé et dans les outils rapides.
Son entrée peut être masquée via la personnalisation des outils.

- **Local :** commandes écrites, minuteur, chrono, Pomodoro, média actif, luminosité (avec l’autorisation Android existante), ouverture d’une application, notes privées, sélecteur de fichiers, ouverture de l’agenda.
- **Voix :** reconnaissance française à la demande lorsque le moteur local Android la fournit. La dictée Android en ligne qui peut transmettre la voix reste une action séparée. Lecture vocale hors ligne si une voix française locale est disponible. Aucune écoute en arrière-plan.
- **IA facultative :** utilisation de Gemini avec la clé personnelle de l’utilisateur, chiffrée via Android Keystore et hors sauvegarde. Sélection du modèle, aperçu avant chaque envoi, annulation et erreurs de quota explicites. Le fournisseur reçoit uniquement la demande et, si elle a été approuvée, l’image choisie. L’application n’active ni facturation ni abonnement. Une clé rattachée à un compte facturé peut générer des frais.
- **Écran :** capture unique avec consentement Android MediaProjection, notification visible, arrêt et expiration ; image sélectionnée en alternative. Aperçu avant éventuel envoi. Les contenus sécurisés ne sont pas contournés.
- **Actions guidées :** le texte d’une suggestion IA est revalidé par une liste fermée de commandes puis confirmé. Brouillons et événements préparés dans l’application choisie, jamais envoyés ou enregistrés automatiquement. Pas de nouveau droit de lire le contenu des autres applications ni d’exécuter des commandes arbitraires.

Les nouvelles autorisations sont demandées uniquement au moment où leur usage est choisi. Ce prototype ne réalise pas de clics libres dans les autres applications, ne démarre pas de conversation vocale permanente et ne remplace pas un assistant système. La version publique stable reste la 1.6.0 jusqu’à validation de l’APK signé avec la clé originale. Aucune fonction médicale, aucun accès SMS, aucun paiement.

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

No analytics, no crash reporting, no accounts. The base app makes network requests for:

- GitHub (`api.github.com`, `github.com`) — release checks and APK downloads
- `lrclib.net` — optional lyrics for the now-playing card (track title, artist and duration)
- `open-meteo.com` — weather widget (a city name, or approximate coordinates from the timezone)
- In **1.7 alpha**, `generativelanguage.googleapis.com` only when optional Gemini is enabled and each request explicitly approved. Android’s optional external dictation may use its own provider.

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
