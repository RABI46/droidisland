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

## Nouveautés

1. **Tester mon installation.** Implémenté. Un seul écran affiche l’état de la bulle, de la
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

## Test d’installation

Depuis l’accueil, ouvrir **Tester mon installation**. L’écran liste les
autorisations et réglages actuels, sans demander d’autorisation supplémentaire.

- **Aperçu de la bulle** affiche une carte fictive dans l’îlot réellement
  attaché à l’écran et ferme le dialogue si la demande est acceptée. Aucun
  message réel n’est lu, enregistré ou envoyé. Il ne s’agit pas d’une
  notification Android publiée dans le volet système.
- Si l’îlot est désactivé, non attaché, masqué, verrouillé, ou interdit en
  orientation paysage, l’aperçu indique qu’il est indisponible. Si un appel,
  une notification réelle ou un îlot déjà déployé occupe l’écran, il indique
  qu’il est occupé et ne remplace pas l’activité en cours.
- Sur Android, vérifier les états d’autorisation refusée/accordée séparément,
  puis activer l’îlot, revenir à l’accueil et lancer l’aperçu. Vérifier la carte
  synthétique dans l’îlot et son retrait. Refaire le test avec l’îlot désactivé
  ou occupé : aucun aperçu ne doit forcer l’affichage ou effacer une activité.
  Ce test vérifie l’aperçu de l’îlot, pas la réception d’un message réel.
