# DroidIsland Assistant — conception avant développement

## Objectif
Adapter les usages de Hey Mint à Android, sans reprendre son code GPL ni changer la licence MIT de DroidIsland. Conserver l'ensemble des outils et réglages de la base publiée v1.6.0, les signatures d’origine et la compatibilité Android 10+. La nouvelle fonction reste désactivable.

## Choix retenu
L'assistant complet progressif (choisi par Rabie), avec un cœur local autonome et une IA distante facultative. Une variante uniquement locale a été envisagée : moins de dépendances, mais pas de compréhension ouverte des demandes. Le port direct du projet macOS a été exclu : technologies et licence différentes.

## Interface
Droidbubble conserve son rendu et sa géométrie. Un bouton « Assistant » s'ajoute à la liste personnalisable d'outils rapides et à l'îlot déployé. Appui explicite sur le micro ou saisie de texte. État de travail, réponse, action confirmée et bouton d'arrêt. Les thèmes et préférences actuelles restent prioritaires. La maquette montre des états fictifs, pas une capture d'APK.

## Étape 1 — socle
- Routeur local à intentions strictement typées : minuteur, chrono, Pomodoro, musique active, ouverture d'une application sélectionnée, réglages compatibles via les mécanismes existants ; aucune exécution shell issue du modèle.
- Commandes écrites sans réseau et dictée française déclenchée par l'utilisateur. Reconnaissance vocale locale lorsque le téléphone la fournit, sinon texte ou moteur vocal en ligne seulement après information et choix. Synthèse vocale système si disponible.
- Notes et listes locales, sélection de fichiers via le sélecteur Android (SAF). Agenda : l'utilisateur choisit d'autoriser la lecture ou ouvre une fiche d'événement à valider. Pas d'accès intégral aux fichiers ou lecture permanente du presse-papiers.
- Actions modifiant un fichier, créant un événement ou préparant un message : aperçu et validation explicite. Les résultats s'appuient sur les retours système, pas sur une simple affirmation du modèle.

## Étape 2 — IA facultative
- Activation éteinte par défaut. Clé Gemini personnelle stockée via Android Keystore (jamais dans Git, sauvegardes, journaux), aucune facturation activée par l'application.
- Connexion et modèle/quota disponibles testés sur le compte de l'utilisateur ; erreurs et quota affichés sans inventer un solde. Mode local reste utilisable si réseau indisponible.
- Demandes au fournisseur limitées aux informations que l'utilisateur choisit de transmettre. Prévisualiser les textes et pièces avant transmission externe. Aucun envoi automatique de contacts, notifications, historique de presse-papiers ou données d'écran.
- L'IA propose une réponse ou un plan structuré, traité et validé par le routeur local. Aucun accès libre au terminal ou à des commandes Shizuku/root.

## Étape 3 — écran et actions guidées
- Capture d'un écran ou d'une fenêtre avec MediaProjection et consentement Android à chaque session requise ; indicateur visible, arrêt immédiat, aucune capture de fenêtre sécurisée contournée. Analyse locale lorsque faisable, sinon consentement séparé avant transmission à Gemini.
- L'accès en lecture de contenus des autres applications est actuellement désactivé dans le service d'accessibilité. Ne pas élargir automatiquement cette autorisation. Préférer intents officiels et actions de notification existantes. L'envoi de réponses ne se fait qu'après aperçu et accord explicite. Aucune saisie de mots de passe, paiement, achat ou action sensible autonome.
- Microphone à la demande ; pas d'écoute en continu ni lancement à la mise sous tension. Consommation batterie et permissions vérifiées.

## Validation et intégration
Développer sur branche dédiée depuis la version 1.6.0 vérifiée, tests des intentions, erreurs, réglages, commandes rejetées, consentement et arrêt ; vérifier les 128 tests de la version précédente et les tests ajoutés. Tester la stabilité de l’îlot, appels, minuteurs, états activité et accessoires. Vérifier la signature d'origine avant de préparer une APK de mise à jour ; aucune clé de remplacement. Ne pas publier avant examen utilisateur et résultats vérifiés. Test physique Galaxy A14 à réaliser par Rabie si appareil indisponible.
