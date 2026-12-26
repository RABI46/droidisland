# DroidIsland après la 1.5.0

## Correctifs et accueil

- Tester les outils qui ont un état durable : suivi de charge, minuteur de sommeil, mode discret et pause. Une fois l’action terminée, son état ne doit plus s’afficher. Les autres outils restent accessibles sans prétendre être actifs. La pause de l’îlot et le verrouillage ne doivent pas être contournés.
- Tester le bouton « Tester mon application » avec et sans îlot disponible : la notification de démonstration passe par le rendu de l’îlot, jamais par le panneau de notifications Android. Elle doit expirer, ne pas s’ajouter à l’historique et ne pas usurper un contact ni permettre une réponse.
- En haut de l’accueil, placer un bouton « Faire un don » qui ouvre la page GitHub Sponsors déjà publiée et un bouton « DroidIsland Plus » qui présente le projet de boutique. L’aperçu n’ouvre aucun paiement et tous les outils actuels restent utilisables.
- Vérifier les tests JVM, compiler les APK de test Android puis répéter les scénarios sur Galaxy A14 si un appareil est accessible. Ne pas publier de nouvelle version sans demande.

## Personnalisation à choisir

1. **Capsule** : lecture rapide en un coup d’œil, dans un format compact.
2. **Carte claire** : texte plus lisible et accès à « Répondre » uniquement pour une notification qui accepte déjà une réponse.
3. **Bandeau discret** : nom de l’application et nombre d’alertes. Aucun nom de contact, texte ou réponse. La confidentialité de base ne doit jamais être payante.
4. **Palettes** : conserver Porcelaine & Indigo, puis envisager Sauge et Argile en clair et sombre, après validation du visuel et mesure du contraste.

## Achats : à configurer avant toute activation

Séparer le don volontaire du déblocage des options. Proposition : un pack cosmétique à achat unique et restaurable, sans abonnement. Pas de prix ni de collecte tant que le canal de distribution n’est pas choisi. L’APK GitHub ne dépend pas de Play Billing. Pour une édition Google Play, utiliser un produit ponctuel Play Billing (sous réserve des règles applicables) et traiter la vérification, l’achat en attente, la validation, la restauration et l’annulation de façon distincte. Pour rester sur GitHub, il faut choisir un prestataire de paiement, une attribution de licence vérifiable et une méthode de récupération après réinstallation. N’intégrer aucune clé secrète dans l’APK.

Sources officielles : [Règles de paiement de Google Play](https://support.google.com/googleplay/android-developer/answer/9858738), [Cycle de vie d’un achat unique](https://developer.android.com/google/play/billing/lifecycle/one-time).
