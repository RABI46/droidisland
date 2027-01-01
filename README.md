# DroidIsland

Un îlot flottant pour Android. Garde tes commandes de musique, d’appel et de minuteur à portée de main, au-dessus de l’application que tu utilises déjà.

<p align="center">
  <a href="https://github.com/RABI46/droidisland/stargazers"><img alt="Étoiles GitHub" src="https://img.shields.io/github/stars/RABI46/droidisland?style=flat-square&logo=github&label=%C3%A9toiles&color=007B4C"></a>
  <a href="https://github.com/RABI46/droidisland/releases"><img alt="Téléchargements" src="https://img.shields.io/github/downloads/RABI46/droidisland/total?style=flat-square&label=t%C3%A9l%C3%A9chargements&color=007B4C"></a>
  <a href="LICENSE"><img alt="Licence MIT" src="https://img.shields.io/github/license/RABI46/droidisland?style=flat-square&color=111111"></a>
  <a href="https://github.com/RABI46/droidisland/releases/latest"><img alt="Dernière version" src="https://img.shields.io/github/v/release/RABI46/droidisland?style=flat-square&label=version&color=007B4C"></a>
</p>
<p align="center">
  <a href="https://github.com/RABI46/droidisland/releases/latest/download/Droidisland.apk"><img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-111111?style=flat-square&logo=android&logoColor=white"></a>
  <img alt="Kotlin et Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-007B4C?style=flat-square&logo=kotlin&logoColor=white">
  <a href="https://github.com/RABI46/droidisland/issues"><img alt="Tickets GitHub" src="https://img.shields.io/github/issues/RABI46/droidisland?style=flat-square&label=tickets&color=111111"></a>
</p>

**[Télécharger l’APK officiel](https://github.com/RABI46/droidisland/releases/latest/download/Droidisland.apk)** · [Notes de version](https://github.com/RABI46/droidisland/releases/latest) · [Signaler un bug](https://github.com/RABI46/droidisland/issues) · [Faire un don libre](#soutenir-le-projet)

## DroidIsland 1.7.2

- **Mises à jour** : notes défilables, bouton d’installation accessible sur les petits écrans et vérifications de signature conservées.
- **Soutien facultatif** : accès aux dons ponctuels GitHub Sponsors, Ko-fi et PayPal.Me depuis l’accueil et les réglages.

## Nouveautés de la 1.7.1

<p align="center"><img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="Nouvelle icône monochrome DroidIsland" width="110"></p>

- **Harmony** : tableau de bord blanc et noir, touches émeraude et rouge, navigation plus claire, commandes et compteurs animés. Les thèmes précédents restent disponibles.
- **Îlot compact** : deux pastilles visibles, même lorsque plusieurs activités sont en cours. Un balayage horizontal donne accès aux autres ; l’îlot développé conserve la liste complète.
- **Icône monochrome** : nouveau symbole noir et blanc, y compris les icônes ronde et adaptative Android.
- **Qualité et fiabilité** : réorganisation du code, meilleure gestion des actions système et des erreurs, couverture de tests élargie.

<p align="center"><a href="docs/presentation/04-DroidIsland-harmony-maquette.jpg"><img src="docs/presentation/04-DroidIsland-harmony-maquette.jpg" alt="Maquette du tableau de bord Harmony" width="310"></a></p>

*Maquette de conception Harmony, pas une capture de la version stable.*

## Illustrations des versions précédentes

<p align="center">
  <a href="docs/presentation/01-DroidIsland-ilot-dynamique.png"><img src="docs/presentation/01-DroidIsland-ilot-dynamique.png" alt="Îlot dynamique : commandes et notifications à portée de main" width="31%"></a>
  <a href="docs/presentation/02-DroidIsland-outils-rapides.png"><img src="docs/presentation/02-DroidIsland-outils-rapides.png" alt="Outils rapides : chrono, minuteur et Pomodoro" width="31%"></a>
  <a href="docs/presentation/03-DroidIsland-personnalisation.png"><img src="docs/presentation/03-DroidIsland-personnalisation.png" alt="Personnalisation : thèmes, dimensions et animations" width="31%"></a>
</p>

*Illustrations de présentation de la version 1.6.0 (pas des captures de la 1.7.1). Cliquer sur une image pour l’agrandir.*

## Nouveautés de la 1.7.0

- **Îlot multi-activités** : la 1.7.0 a introduit les activités indépendantes ; depuis la 1.7.1, deux sont visibles à la fois, avec défilement pour les activités supplémentaires. Les appels restent prioritaires.
- **Alertes système** : casque Bluetooth ou filaire, volume, mode avion, Wi-Fi, VPN, partage de connexion, USB, économie d’énergie et autres états compatibles. Durée et visibilité personnalisables. La batterie du casque n'est affichée que si Android la fournit.
- **Outils rapides** : chrono, minuteur, Pomodoro, alerte de charge, stationnement, calculatrice, mini-liste, ticket, sommeil, scanner QR et document, dessin, bibliothèque locale, compte à rebours daté et commandes volume/luminosité.
- **Personnalisation** : thèmes clair, AMOLED, Porcelaine & Indigo, accents bleu et lagon ; styles de l’îlot Material, Verre et DroidIsland, dimensions et animations réglables.
- **Suivi d’activités** : progression de livraison, GPS et téléchargements via les notifications Android compatibles ; mesures de charge réelles ; restauration locale des outils de chronométrage.
- **Confidentialité** : scanner et bibliothèque hors ligne, import/export à la demande ; accès Caméra uniquement pour la capture et appareils à proximité pour les alertes Bluetooth. Les retours ouvrent un ticket du dépôt DroidIsland ; aucune adresse de support tierce et aucun envoi automatique de pièces jointes.

Les nouvelles interfaces sont disponibles en français et en anglais. Dans les autres langues proposées, les libellés non traduits utilisent l’anglais par défaut.

Les alertes et commandes dépendent des signaux fournis par Android et des autorisations choisies. Le scanner ne propose ni OCR ni correction automatique de perspective. Android peut retarder certaines actions pendant la veille ; le suivi des colis ne remplace pas un service de suivi dédié.

## Installer ou mettre à jour

1. Télécharge `Droidisland.apk` depuis la dernière version GitHub.
2. Ouvre l’APK et suis les indications d’Android. Si ton téléphone le demande, autorise l’installation depuis l’application qui a ouvert le fichier.
3. **Si DroidIsland est déjà installée, ne la désinstalle pas.** La mise à jour utilise la même signature et s’installe par-dessus pour garder tes réglages.

DroidIsland demande **Android 10 ou plus récent**. Certaines commandes dépendent de la version d’Android, de l’application contrôlée et des autorisations que tu as activées.

## L’îlot, la Droidbar et les réglages

- **Îlot** : musique, appels en cours, notifications et réponses rapides, charge et activités. L’apparence et les cartes sont réglables.
- **Droidbar** : une barre latérale pour les favoris, raccourcis et réglages rapides.
- **Automatismes** : déclenche des actions à l’heure ou à l’événement choisi. Le simulateur montre les actions prévues sans les exécuter. La surveillance des déclencheurs et les vérifications automatiques des mises à jour fonctionnent pendant que le service DroidIsland est actif ; elles ne sont pas garanties si Android arrête ce service.

L’affichage de l’îlot nécessite l’autorisation d’afficher par-dessus les autres applications. L’accès aux notifications sert aux aperçus, réponses et commandes média. L’accessibilité sert à certains gestes et actions système. Shizuku ou le root ne sont nécessaires que pour certaines commandes avancées.

La localisation du stationnement est demandée quand tu choisis d’enregistrer un point, jamais en arrière-plan pour cet outil. Le point, le ticket épinglé, la mini-liste et les fichiers de la bibliothèque sont conservés localement. Les fichiers de la bibliothèque sont exclus des sauvegardes Android ; les exports ne sont effectués que sur demande. Ouvrir un itinéraire transmet le point à l’application de cartographie choisie. Les mises à jour consultent GitHub ; la météo et les paroles utilisent des services externes lorsqu’elles sont utilisées.

## Développement

Le code d’une version distribuée est disponible dans son [tag GitHub](https://github.com/RABI46/droidisland/tags). Pour compiler localement, utilise JDK 17 et le SDK Android 36 :

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Le paquet Android est `com.droidisland.app`. Les APK destinés à la publication doivent être signés avec la clé d’origine. La clé et sa configuration ne doivent jamais être ajoutées au dépôt. Le vérificateur de mises à jour contrôle le paquet, le numéro de version et le certificat, ainsi que l’empreinte du fichier lorsque GitHub la fournit.

## English summary

DroidIsland is an Android overlay with a floating island, a sidebar and optional automations. Version 1.7.2 fixes the update sheet on small screens and adds optional donation choices (GitHub Sponsors, Ko-fi and PayPal.Me). Version 1.7.1 introduced the Harmony dashboard, a monochrome launcher icon, and two compact visible activities with horizontal paging. It retains configurable system alerts, offline quick tools, and appearance settings. [Download the official APK](https://github.com/RABI46/droidisland/releases/latest/download/Droidisland.apk). Install it over the previous version to keep your settings.

## Licence

[MIT](LICENSE).

## Soutenir le projet

DroidIsland reste gratuit et open source. Vous pouvez soutenir son développement avec un don ponctuel du montant de votre choix :

- [GitHub Sponsors](https://github.com/sponsors/RABI46?frequency=one-time)
- [Ko-fi](https://ko-fi.com/rabi46)
- [PayPal.Me](https://paypal.me/kahlaouiM?locale.x=fr_FR&country.x=FR)

Aucun abonnement n’est nécessaire pour un don ponctuel. Le don est facultatif et ne débloque ni ne restreint de fonctionnalités.
