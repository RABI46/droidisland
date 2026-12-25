# Validation de DroidIsland Assistant 1.7.0-alpha1 (25 décembre 2026)

- Base : tag v1.6.0, commit 763f244f22b32d4090ff4d67e80be57e8b03a5d0.
- Gradle 9.1.0 / JDK 17 / Android SDK 36, testDebugUnitTest + assembleDebug : build réussi.
- 145 tests JVM dans 34 suites ; 0 échec, 0 erreur, 0 ignoré (128 préexistants, 17 nouveaux).
- Les tests ajoutés couvrent le routeur de commandes, limites de taille, consentement, modèle/API, intégration privée, conservation de la configuration accessibilité, état de travail, et non-régression des minuteurs/chronos locaux.
- APK de test debug : package com.droidisland.app.assistanttest, versionCode 13, versionName 1.7.0-alpha1-test. Signature v2 vérifiée. Installation parallèle à la version stable uniquement. SHA-256 abe43b49229e50011b7efa90b1b0a6052b8f002998194331c999666982f392a8.
- Le manifeste conserve les permissions existantes, ajoute RECORD_AUDIO à la demande ; aucune permission de service micro permanent. Les nouveaux composants sont non exportés. Aucun changement de canRetrieveWindowContent=false.
- L'assistant utilise des intents Android pour les applications et les brouillons, sans clics arbitraires. L'IA est facultative et désactivée initialement, pas de clé intégrée. Capture unique avec le consentement du système, aperçu et choix explicite avant transmission.
- Non testé physiquement : Samsung Galaxy A14, reconnaissance et synthèse vocales installées, capture MediaProjection selon la version Android, véritable clé Gemini et quota, interactions externes. Aucun résultat de test physique ni de requête Gemini réelle n'est simulé.
- Pas de signature release, pas de publication, pas de modification de main. Une release requiert la clé originale et une validation physique.
