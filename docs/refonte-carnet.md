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

- **Aperçu de la bulle** affiche un exemple dans l’application, pas par-dessus
  les autres applications. La notification Android est un test distinct.
- **Envoyer une notification Android de test** utilise une catégorie dédiée,
  avec un texte fictif et une expiration au bout d’une minute. Aucun message
  réel n’est lu, enregistré ou envoyé. La notification n’est pas destinée à
  déclencher la bulle de DroidIsland.
- Sur Android, tester avec l’autorisation refusée, puis accordée. Vérifier la
  notification dans le volet, bloquer sa catégorie, puis vérifier que le
  bouton ouvre les réglages de la catégorie et que l’état est actualisé au retour.
  Le test confirme seulement que l’application a demandé à Android de publier
  l’alerte, pas qu’Android l’a affichée à l’écran verrouillé.
