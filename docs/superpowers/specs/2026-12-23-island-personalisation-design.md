# DroidIsland — personnalisation et outils

Base : version publiée v1.5.1. Approche : développer dans l'architecture Kotlin/Compose existante, plutôt que réécrire l'application ou recopier du code décompilé d'un autre APK. Les cinq fonctions approuvées sont indépendantes mais partagent les réglages et l'îlot. Aucun nouveau droit Android, lecture de SMS, détection de paiement ni abonnement. Conserver les réglages et les fonctions existants.

- Boîte à outils : ordre et visibilité choisis par l'utilisateur, état actif toujours visible, valeurs par défaut identiques.
- Pomodoro : travail et pauses paramétrables, cycles, pause/reprise et remise à zéro, état visible dans l'activité de l'îlot, temps monotone ; pas de garantie d'alarme exacte en arrière-plan.
- Animation : trois profils portant sur les courbes des transitions réelles, conserver le réglage de vitesse et les valeurs existantes.
- Calibrage : réglage fin et aperçu de la position réelle ; utiliser la découpe détectée si disponible, possibilité de réglage manuel et retour aux valeurs par défaut.
- Sauvegarde : export JSON versionné et import de l'ancien format, liste sûre des réglages, vérification avant toute application et confirmation. Pas de données des notifications, comptes, clés, état de permissions ou contenus privés.

Préparation sur une branche dédiée à partir de la dernière version stable. Valider les tests existants et nouveaux, compilation de développement, vérification de la portée des modifications, puis commit et push. Ne pas publier d'APK non signé en tant que version officielle.
