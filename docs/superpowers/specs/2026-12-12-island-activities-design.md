# Activités de l’îlot : chrono, charge, minuteur et réveil

Base : DroidIsland 1.4.0, commit `1ae155a68f720eb2781585b8fc46557a291d7a7f`. Décisions utilisateur validées le 12 décembre 2026.

- Chrono à tours : démarrer, mettre en pause/reprendre, marquer un tour et consulter le total et les tours en dépliant l’îlot. Remise à zéro volontaire.
- Suivi de charge : dans la vue dépliée, niveau initial et actuel, durée observée. Ne jamais fabriquer une heure de fin, un niveau initial ou une heure de branchement. Si l’appli démarre en cours de charge, distinguer la reprise du suivi du branchement.
- Minuteur : 1, 5 ou 10 minutes, durée libre positive et relance de la dernière durée utilisée. Garder les contrôles des minuteurs déjà détectés.
- Réveil : en mode compact, option pour afficher le temps restant plutôt que l’heure. Les deux restent visibles en mode déplié. Lecture du prochain réveil Android uniquement, en conservant la fenêtre existante de 12 h.

## Approches
Le réglage seul et une démonstration isolée ne répondent pas au choix de nouvelles activités. On enrichit donc les surfaces présentes (Charge, Minuteurs et Réveils) et on ajoute un chrono distinct. Le minuteur local reste indépendant du minuteur détecté par notification, ce qui évite de mettre en pause ou d’arrêter le mauvais. Pas de nouveau profil, permission, dépendance, publication, ni changement de l’ordre relatif des activités existantes. Respecter l’écran verrouillé et le comportement de la 1.4.0 pour les autres activités.
