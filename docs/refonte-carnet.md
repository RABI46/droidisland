# DroidIsland · Carnet lagon

La refonte change le thème de l’application et de ses écrans de réglages, sans
déplacer les commandes ni modifier les autorisations. L’apparence de Droidbubble
et de Droidbar au-dessus des autres applications reste régie par leurs réglages.

- Clair : fond ardoise pâle, accent vert lagon, détail ocre.
- Sombre : ardoise profonde, accent menthe et détail ambre.
- Icônes choisies redessinées d’un trait irrégulier, sans doubler les contours ;
  le titre reçoit un soulignement court et la typographie du reste de l’interface
  ne change pas. Les icônes de navigation gardent leur libellé d’accessibilité.
- La palette suit le mode clair/sombre et ne dépend plus du fond d’écran.

## Nouveautés proposées (non implémentées)

1. **Tester mon installation.** Un seul écran affiche l’état de la bulle, de la
   barre et de leurs autorisations. Un test local simule une alerte, sans lire de
   message réel, et aide à distinguer un souci d’autorisation d’un souci d’affichage.
   C’est le premier ajout recommandé.
2. **Sauvegarder et restaurer ses réglages.** Un fichier local versionné, avec
   aperçu des réglages avant import, sans historique de notifications, titres de
   messages, secrets ni autorisations.
3. **Lancer une scène en un geste.** Des profils nommés, par exemple Travail,
   Trajet et Nuit, regroupent les réglages existants de la bulle et de la barre.
   Commencer par le changement manuel et réversible avant d’ajouter des déclencheurs.

## À vérifier sur Android

Basculer clair/sombre et changer de fond d’écran ; vérifier les trois onglets,
le défilement de l’en-tête, les libellés grossis et TalkBack. Ouvrir Droidbubble et
Droidbar, modifier un réglage puis relancer l’application pour vérifier sa conservation.
