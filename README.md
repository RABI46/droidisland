# DroidIsland

Un îlot flottant pour Android. Garde tes commandes de musique, d’appel et de minuteur à portée de main, au-dessus de l’application que tu utilises déjà.

**[Télécharger l’APK officiel](https://github.com/RABI46/droidisland/releases/latest/download/Droidisland.apk)** · [Notes de version](https://github.com/RABI46/droidisland/releases/latest) · [Signaler un bug](https://github.com/RABI46/droidisland/issues)

## Aperçu de DroidIsland 1.6.0

<p align="center">
  <a href="docs/presentation/01-DroidIsland-ilot-dynamique.png"><img src="docs/presentation/01-DroidIsland-ilot-dynamique.png" alt="Îlot dynamique : commandes et notifications à portée de main" width="31%"></a>
  <a href="docs/presentation/02-DroidIsland-outils-rapides.png"><img src="docs/presentation/02-DroidIsland-outils-rapides.png" alt="Outils rapides : chrono, minuteur et Pomodoro" width="31%"></a>
  <a href="docs/presentation/03-DroidIsland-personnalisation.png"><img src="docs/presentation/03-DroidIsland-personnalisation.png" alt="Personnalisation : thèmes, dimensions et animations" width="31%"></a>
</p>

*Illustrations de présentation de la version stable. Cliquer sur une image pour l’agrandir.*

## Nouveautés de la 1.5.0

- **Chrono + minuteur.** Lance les deux et ouvre l’îlot pour les voir en même temps. Chacun a ses commandes ; la bulle réduite n’affiche toujours qu’un seul des deux.
- **Outils rapides.** Ouvre le panneau depuis l’îlot déployé ou depuis les réglages de l’îlot.

| Outil | Ce qu’il fait |
| --- | --- |
| Pause de l’îlot | Le masque pendant 15, 30 ou 60 minutes sans couper les notifications Android. |
| Alerte de charge | Te prévient quand la batterie atteint le seuil choisi, par exemple 80 %. |
| Stationnement | Mémorise ta position sur demande et ouvre l’itinéraire retour quand tu en as besoin. |
| Minuteur sommeil | Met en pause la musique ou le podcast après la durée choisie, si DroidIsland a accès aux commandes du média. |
| Mode discret | Masque les noms, aperçus et réponses rapides dans l’îlot. |
| Ticket épinglé | Ouvre rapidement un PDF ou une image de QR code que tu as choisi. |
| Calcul express | Calcule une remise ou répartis une addition sans quitter ce que tu fais. |
| Mini-liste | Garde une courte liste de tâches et coche-les depuis le panneau. |

Android peut retarder le minuteur sommeil en veille. Le thème **Porcelaine & Indigo**, la Droidbar et les automatismes restent disponibles.

## Installer ou mettre à jour

1. Télécharge `Droidisland.apk` depuis la dernière version GitHub.
2. Ouvre l’APK et suis les indications d’Android. Si ton téléphone le demande, autorise l’installation depuis l’application qui a ouvert le fichier.
3. **Si DroidIsland est déjà installée, ne la désinstalle pas.** La mise à jour utilise la même signature et s’installe par-dessus pour garder tes réglages.

DroidIsland demande **Android 10 ou plus récent**. Certaines commandes dépendent de la version d’Android, de l’application contrôlée et des autorisations que tu as activées.

## L’îlot, la Droidbar et les réglages

- **Îlot** : musique, appels en cours, notifications et réponses rapides, charge et activités. L’apparence et les cartes sont réglables.
- **Droidbar** : une barre latérale pour les favoris, raccourcis et réglages rapides.
- **Automatismes** : déclenche des actions à l’heure ou à l’événement choisi. Le simulateur montre les actions prévues sans les exécuter.

L’affichage de l’îlot nécessite l’autorisation d’afficher par-dessus les autres applications. L’accès aux notifications sert aux aperçus, réponses et commandes média. L’accessibilité sert à certains gestes et actions système. Shizuku ou le root ne sont nécessaires que pour certaines commandes avancées.

La localisation du stationnement est demandée quand tu choisis d’enregistrer un point, jamais en arrière-plan pour cet outil. Le point, le ticket épinglé et la mini-liste restent sur l’appareil. Ouvrir un itinéraire transmet le point à l’application de cartographie choisie. Les mises à jour consultent GitHub ; la météo et les paroles utilisent des services externes lorsqu’elles sont utilisées.

## Développement

Le code d’une version distribuée est disponible dans son [tag GitHub](https://github.com/RABI46/droidisland/tags). Pour compiler localement, utilise JDK 17 et le SDK Android 36 :

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Le paquet Android est `com.droidisland.app`. Les APK destinés à la publication doivent être signés avec la clé d’origine. La clé et sa configuration ne doivent jamais être ajoutées au dépôt. Le vérificateur de mises à jour contrôle le paquet, le numéro de version et le certificat, ainsi que l’empreinte du fichier lorsque GitHub la fournit.

## English summary

DroidIsland is an Android overlay with a floating island, a sidebar and optional automations. Version 1.5.0 adds simultaneous stopwatch and countdown controls in the expanded island and eight quick tools. [Download the official APK](https://github.com/RABI46/droidisland/releases/latest/download/Droidisland.apk). Install it over the previous version to keep your settings.

## Licence

[MIT](LICENSE). Pour soutenir le projet : [GitHub Sponsors](https://github.com/sponsors/RABI46).
