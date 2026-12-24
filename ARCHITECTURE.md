# Architecture d'Antiscroll

Ce document explique comment l'appli fonctionne, pourquoi elle est construite ainsi, et ce qui
est fragile. Lisez-le avant de modifier la détection ou les règles de blocage.

## Vue d'ensemble

```
 YouTube / Instagram / TikTok à l'écran
            │  événements d'accessibilité (fenêtre, contenu, défilement)
            ▼
 ┌──────────────────────── service/AntiscrollService ────────────────────────┐
 │  1. lit le nom de l'appli + les identifiants de vues (jamais le texte)     │
 │  2. FeedDetector + SharedFeedGate  → Detection (Ignored / OtherScreen /    │
 │                                       ShortFeed)                           │
 │  3. SessionTracker.update()         → Action (None / Warn / Block / Eject) │
 │  4. exécute l'action : Notifier, BlockOverlay, gestes BACK/HOME            │
 │     (EjectSequencer)                                                       │
 │  + mode hardcore : FeedScrollMeter mesure le scroll du fil d'accueil       │
 └──────────────┬──────────────────────────────────────────────┬──────────────┘
                │ LiveStatus (StateFlow en mémoire)             │ StatsRepository
                ▼                                               ▼ (DataStore)
        ui/AppActivity (Compose)   ◄──── SettingsRepository (DataStore) ────┘
```

Il n'y a pas de serveur. L'appli et le service tournent dans le même processus et partagent
l'état en direct par `LiveStatus`, un simple objet en mémoire.

## Les paquets

| Paquet | Rôle | Dépend d'Android ? |
|---|---|---|
| `core/` | toute la logique de décision : détection, temps, blocage, mises à jour | non (sauf `org.json`) : testé en JVM pur |
| `service/` | le service d'accessibilité, l'écran de blocage, les notifications | oui |
| `data/` | réglages et statistiques (DataStore), accès GitHub pour les mises à jour | oui |
| `ui/` | écrans Compose : Accueil, Apps, Limites, écran de blocage, bannière de mise à jour | oui |

**Règle de conception** : toute décision va dans `core/`, avec l'heure passée en paramètre
(`nowMs`). Le service ne fait que traduire les événements Android en appels à `core/` puis
exécuter le résultat. C'est ce qui rend le comportement testable sans téléphone. Le service
est testé de bout en bout avec un écran simulé (`service/ServiceHarness`) : gardez-le aussi mince que possible.

## Fichiers clés

| Fichier | Contenu |
|---|---|
| `core/MonitoredApp.kt` | les 3 applis surveillées et leurs noms de paquets |
| `core/DetectionRules.kt` | **tous les identifiants de vues** propres à chaque appli |
| `core/FeedDetector.kt` | `ScreenSnapshot` → `Detection` ; heuristique « pager vertical plein écran » |
| `core/SharedFeedGate.kt` | exception pour une vidéo envoyée en message |
| `core/PauseGate.kt` | pendant une pause : messages et profil Instagram seulement |
| `core/SessionTracker.kt` | compte le temps, décide alerte / blocage / fermeture (`Action`) |
| `core/EjectSequencer.kt` | séquence de gestes pour fermer un flux (BACK puis HOME) |
| `core/FeedScrollMeter.kt` | mode hardcore : budget de scroll du fil d'accueil |
| `core/puzzle/` | mode jeu : les casse-têtes (`Puzzles.kt`), règles d'une série (`PuzzleSeries.kt`), verrou des applis (`PuzzleLock.kt`) |
| `core/Limits.kt` | durées et réglages utilisés par le tracker |
| `core/DayStats.kt` | statistiques d'une journée, encodage pour le stockage, historique 30 jours, vue « aujourd'hui » de l'accueil |
| `core/UpdateCheck.kt`, `core/UpdateController.kt` | comparaison de versions, machine à états de la mise à jour |
| `service/AntiscrollService.kt` | colle Android ↔ `core/` |
| `service/ScreenReader.kt` | parcours de l'arbre d'accessibilité → `ScreenSnapshot` |
| `service/OverlayWindow.kt` | fenêtre Compose plein écran `TYPE_ACCESSIBILITY_OVERLAY`, partagée par les deux écrans suivants |
| `service/BlockOverlay.kt` | affiche `BlockScreen` (mode classique) et, depuis son bouton « Mini-jeu », les casse-têtes |
| `service/AppIcon.kt` | icône de l'appli : normale ou cadenas pendant un blocage |
| `service/PuzzleOverlay.kt`, `ui/PuzzleScreen.kt` | mode jeu : écran des casse-têtes |
| `data/SettingsRepository.kt` | `Settings` (ce que l'utilisateur règle) et leur conversion en `Limits` |
| `data/GithubUpdates.kt` | requête à l'API GitHub, téléchargement, installation via `PackageInstaller` |
| `data/InstallResultReceiver.kt` | réponse d'Android à l'installation, transmise au contrôleur |
| `res/xml/accessibility_service.xml` | événements écoutés par le service, droits demandés |

## Détection

À chaque changement de fenêtre, changement de contenu (au plus toutes les 800 ms) ou défilement
dans une appli surveillée, le service parcourt l'arbre d'accessibilité de l'écran actif
(400 nœuds au plus, nœuds invisibles ignorés) et en tire un `ScreenSnapshot` :
nom du paquet, identifiants de vues (`viewIdResourceName`), et présence d'un pager vertical
plein écran.

`FeedDetector.detect` décide alors, dans cet ordre :

1. Appli non surveillée ou désactivée → `Ignored`.
2. TikTok → `ShortFeed` : toute l'appli est un flux.
3. Un identifiant de `DetectionRules.feedViewIds` est présent → `ShortFeed`.
4. Heuristique de secours (YouTube, Instagram) : un `ViewPager` vertical qui couvre ≥ 85 % de
   l'écran et peut défiler vers le bas → `ShortFeed`. Les `RecyclerView` ne comptent pas, sinon
   l'accueil de YouTube passerait pour des Shorts.
5. Sinon → `OtherScreen` (l'appli est ouverte, mais hors du flux).

Batterie : hors des applis surveillées, le service ne demande à Android que les changements de
fenêtre (`updateListening`), pas les changements de contenu ni les défilements. Il redemande tout dès
qu'une appli surveillée s'ouvre, et ne se restreint qu'après 5 s sans aucune visible.

### Identifiants de vues : ce qui est sûr et ce qui ne l'est pas

Les identifiants viennent du code interne de YouTube et d'Instagram. **Ils ne sont pas
documentés et peuvent changer à chaque mise à jour de ces applis.** Ils sont tous regroupés dans
`DetectionRules.kt` pour être corrigés en un seul endroit.

| Liste | Sert à | Statut |
|---|---|---|
| `feedViewIds` YouTube (`reel_recycler`, `reel_player_page_container`, `reel_watch_player`) | reconnaître les Shorts | en place depuis la v0.1.0, avec l'heuristique de secours en appui |
| `feedViewIds` Instagram (`clips_viewer_*`, `clips_video_container`) | reconnaître les Reels | idem |
| `MESSAGE_VIEW_IDS` (`direct_thread_header`, `direct_thread_view`, …) | reconnaître une conversation Instagram | `direct_thread_header` et `row_thread_composer_edittext` relevés par un autre projet public (Instagram 451) ; les autres **devinés** |
| `INBOX_VIEW_IDS` (`direct_inbox_action_bar`, …) | reconnaître la liste des conversations | `direct_inbox_action_bar` relevé par un autre projet public ; l'autre **deviné** |
| `PROFILE_VIEW_IDS` (`profile_tab_layout`, …) | reconnaître un profil | relevés par un autre projet public (Instagram 451) |
| `TAB_BAR_VIEW_IDS` Instagram (`tab_bar`, `feed_tab`, `clips_tab`, …) | savoir si l'écran précédent avait la barre d'onglets | relevés par deux autres projets publics, pas encore sur le téléphone de Matthieu ; `selected` n'est annoncé qu'après un premier changement d'onglet |
| `NOT_FEED_VIEW_IDS` liste des conversations Instagram (`INBOX_VIEW_IDS`) | ne pas compter son défilement comme du fil | voir plus haut |
| `NOT_FEED_VIEW_IDS` stories Instagram (`reel_viewer_*`) | ne pas compter les stories comme du scroll de fil | **devinés, non confirmés** |
| `NOT_FEED_VIEW_IDS` YouTube (`watch_player`, `player_view`) | ne pas compter la page d'une vidéo regardée | **non confirmés** |
| `MESSAGING_PACKAGES` | messageries d'où peut venir une vidéo envoyée | noms de paquets publics, fiables |

Attention au piège : dans le code d'Instagram, « reel » désigne les **stories**, et les Reels
s'appellent « clips ». Dans celui de YouTube, « reel » désigne les **Shorts**.

Quand une détection casse, relevez les identifiants de l'écran concerné (voir le README,
`uiautomator dump`), mettez à jour `DetectionRules`, et ajoutez un cas dans `FeedDetectorTest`.

## Mode classique

Réglages : durée de session (20 min par défaut), pause (5 min), plafond quotidien (aucun),
alerte à 80 %.

`SessionTracker.update` est appelé à chaque scan et chaque seconde tant qu'on est dans un flux
(le temps passe aussi quand on regarde sans scroller) :

- Le temps de session s'accumule tant que la détection est `ShortFeed`. Un écart de plus de 10 s
  entre deux appels n'est compté que pour 10 s (événements manqués, téléphone en veille).
- La session est **commune aux trois applis** : passer d'Instagram à YouTube ne la remet pas à zéro.
- Sortir du flux moins de 2 min (`graceMs`) ne remet pas la session à zéro.
- À 80 % : `Action.Warn` → notification.
- À la limite (ou au plafond quotidien) : `Action.Block`. Le service fait **BACK, puis HOME
  400 ms plus tard, puis affiche l'écran de blocage 300 ms après** (`EjectSequencer.onBlock`).
  Afficher le blocage directement, ou faire HOME seul, laisse YouTube passer la vidéo en
  incrustation (popup) par-dessus l'écran d'accueil.
- Pendant la pause, toute réouverture d'une appli surveillée réaffiche l'écran de blocage.
- **Autre appli par-dessus** (`PhoneState`) : un appel qui sonne (`AudioManager.MODE_RINGTONE`) ou une
  autre appli qui s'ouvre en plein écran enlève l'écran de blocage (et le jeu du mode jeu), sans
  lever le blocage. Limite : en silencieux, Android peut ne pas annoncer la sonnerie.
- Écran éteint sur une vidéo : le temps ne compte plus.
- **Messages Instagram** (`PauseGate`) : pendant une pause ou au plafond du jour, ouvrir Instagram
  l'envoie sur ses messages (`INBOX_LINKS`, trois liens essayés dans l'ordre, 3 s chacun).
  Messages, conversations, profil et vidéo envoyée en message restent utilisables. Un autre onglet
  (accueil, recherche, Reels) ferme l'appli et affiche l'écran de blocage. L'écran est relu chaque
  seconde pendant ce temps. Si les messages ne sont jamais reconnus (identifiants ou lien changés),
  Instagram est bloqué en entier.
- **Plafond quotidien** : le blocage dure jusqu'à minuit et ne ferme que le flux (le reste de
  l'appli reste ouvert, sauf sur Instagram). L'écran dit « Demain », sans compte à rebours, et s'enlève seul après la
  durée d'une pause (le flux, lui, reste fermé). Il ne compte qu'un seul blocage dans les stats.
- La pause est enregistrée (`SavedPause`, clé `pause` du DataStore `stats`) : elle reprend si Android
  relance le service. Décocher une appli, passer en hardcore ou changer le plafond du jour pendant
  une pause ne s'applique qu'à sa fin (`Settings.heldDuringPause`) ; un message le dit dans Apps et Limites.
- **Mini-jeux** : l'écran de blocage a un bouton « Mini-jeu » qui ouvre `PuzzleGameScreen` dans la
  même fenêtre (mêmes casse-têtes et même niveau `Difficulty` que le mode jeu hardcore, réglé
  dans Limites). « Retour à la pause » ou la touche retour revient au blocage. Série réussie :
  `SessionTracker.onMiniGameWon`, selon la cause du blocage (`TrackerState.blockCause`, gardée
  pendant toute la pause même quand l'écran affiche « Toujours en pause ») :
  - limite de session : la pause restante est réduite de 10 % (`PAUSE_CUT_RATIO`) ;
  - plafond quotidien : 5 % du plafond (`DAY_BONUS_RATIO`) s'ajoutent à `dailyBonusMs` et le
    blocage est levé (on est déjà sur l'accueil du téléphone).
  On peut rejouer tant que la pause dure. Le bonus est sauvegardé avec la journée (4ᵉ champ de
  `DayStats`) et repart de zéro le lendemain.

## Mode hardcore

Désactivé par défaut. Les curseurs de temps sont grisés.

- **Flux de vidéos courtes** : fermé dès qu'il s'ouvre (`Action.Eject`, même séquence BACK puis
  HOME). Tant que le flux reste à l'écran, la séquence est relancée au plus toutes les 1,5 s.
  Chaque ouverture compte comme un blocage dans les statistiques.
- **Vidéo envoyée en message** (`SharedFeedGate`) : un flux ouvert juste après une messagerie
  (WhatsApp, Messenger…) ou une conversation Instagram est marqué `shared` et n'est pas fermé.
  La marque tombe au premier défilement vers une autre vidéo, ou après 3 min. Instagram ne donne
  souvent pas la distance de défilement (`scrollDeltaY = 0`) et envoie des défilements pendant la
  lecture : seul un changement de `fromIndex`, un glissement d'¼ d'écran du premier élément ou un
  grand `scrollDeltaY` termine la vidéo envoyée (sans aucune de ces infos, tout défilement la termine).
  Filet de secours : un reel ouvert depuis un écran Instagram sans barre d'onglets est aussi
  `shared`, seulement après avoir vu cette barre une fois (identifiants confirmés). L'onglet Reels
  et un reel ouvert depuis le fil viennent d'un écran avec la barre : ils restent fermés.
- **Fil d'accueil** (fil Instagram, accueil YouTube) : `FeedScrollMeter` mesure le temps passé à
  parcourir le fil. Le temps entre deux défilements compte s'il fait moins de 20 s (on lit les
  posts en faisant défiler) ; un défilement isolé compte pour 1 s. Au-delà du budget (1, 2 ou
  5 min, 2 par défaut), le fil est fermé, et le reste à chaque nouveau défilement.
  Le compteur repart de zéro à chaque réouverture de l'appli, ou après 10 min sans scroller.
  - Ne comptent pas : défilements horizontaux (stories, carrousels), stories, conversations et
    liste des conversations Instagram, page d'une vidéo YouTube regardée (`NOT_FEED_VIEW_IDS`).
  - Faux défilements ignorés : ceux des 2 premières secondes après l'ouverture (chargement,
    retour en haut), et ceux où la position dans la liste n'a pas changé (`fromIndex`,
    `toIndex`, ou le haut du premier post qui bouge d'au moins 24 px) : une vidéo qui se lance
    dans le fil envoie aussi des événements de défilement.

### Mode jeu (option du hardcore, désactivée par défaut)

- Chaque fermeture hardcore (flux de vidéos courtes ou fil d'accueil) verrouille toutes les
  applis surveillées (`PuzzleLock`), après 1 s pour laisser passer les gestes BACK/HOME.
- Tant que c'est verrouillé, ouvrir une appli surveillée affiche `PuzzleGameScreen` par-dessus.
- Une série = casse-têtes de types différents tirés au hasard parmi 11 (calcul mental, suite
  logique, mémoire de cases, nombres dans l'ordre, mot mélangé, pays et drapeaux, planisphère,
  capitales, chronologie, Stroop des couleurs, Feu vert), limités aux jeux cochés dans Limites › Jeux. Le niveau (`Difficulty`) fixe
  leur nombre, le temps et la difficulté de chacun : Facile 3 en 1 min, Difficile 4 en 1 min,
  Extrême 5 en 45 s.
  Erreur : la bonne réponse s'affiche 2 s (`MISS_SHOW_MS`, « Raté. Japon : Tokyo. », cases
  rallumées, bon drapeau sélectionné…), appuis ignorés, puis nouvelle série. Chaque jeu passe
  sa correction à `onFailed(String)`. Temps écoulé : nouvelle série tout de suite. Réussite : verrou levé, l'appli est utilisable.
- Jeux de géographie (`Countries`, `WorldMap`, `ui/GeoGames.kt`) : relier 3/4/5 pays à leur
  drapeau ; trouver 2/3/4 pays d'affilée sur le planisphère (4, 4 puis 6 propositions, zoom
  auto sur les petits pays). Pays à trouver et propositions tirés parmi les 165 pays, tous
  équiprobables à tous les niveaux. Carte et drapeaux embarqués, sources et licences : `tools/geo/README.md`.
- Capitales (`Capitals`, `ui/MoreGames.kt`) : un pays, sa capitale parmi 4/4/6 propositions,
  2/3/4 pays d'affilée. Pays et propositions tirés parmi les 165 pays, tous équiprobables à
  tous les niveaux (comme les jeux de géographie).
- Chronologie (`HistoricEvents`) : toucher 3/4/5 événements du plus ancien au plus récent,
  espacés d'au moins 100/30/10 ans. L'année s'affiche dès qu'on touche un événement.
- Stroop des couleurs : un nom de couleur écrit dans une autre encre, toucher l'encre.
  3/4/5 manches d'affilée, 4/5/6 couleurs ; boutons pastilles (Facile), noms (Difficile),
  noms écrits dans une couleur trompeuse (Extrême).
- Feu vert (`ui/ReflexGame.kt`) : un rond gris change de couleur après une attente au hasard ;
  le toucher s'il devient vert, jamais sinon. 3/4/5 verts, 0,8/0,6/0,45 s pour réagir, pièges
  rouges (Difficile), rouge et orange (Extrême). Trop tôt, trop tard ou piège : raté. Attentes
  plus courtes aux niveaux durs : la partie prend au pire 30 % du temps de la série (testé).
- `WordSafeText` (`ui/GeoGames.kt`) réduit la police d'un nom de pays ou de capitale jusqu'à
  ce qu'aucun mot ne soit coupé (testé sur 320 dp avec police à 150 %).
- Le verrou vit dans le service (pas sauvegardé) : il saute si Android relance le service.

## État du service dans l'appli

- `isServiceEnabled` dit si le service est activé dans Android ; `Live.serviceRunning` s'il tourne
  vraiment. Activé mais pas lancé après 4 s : la carte « Antiscroll est arrêté » s'affiche.
- En hardcore, l'Accueil montre les fermetures (total et barres de la semaine), pas les minutes.

## Icône de l'appli

- Pendant un blocage (pause, plafond du jour, ou jeu à réussir en mode jeu), l'icône du lanceur
  devient un cadenas ; elle redevient normale à la fin. Le hardcore sans mode jeu ferme le flux
  sans bloquer dans la durée : l'icône n'y change pas.
- Deux `activity-alias` du manifeste (`.ui.MainActivity` et `.ui.MainActivityBlocked`) visent
  `AppActivity` ; `AppIcon` en active une et désactive l'autre. **Ne pas les renommer** : les
  raccourcis posés sur l'écran d'accueil pointent vers eux.
- Le service vérifie chaque seconde (`updateIcon`), sauf quand Antiscroll est à l'écran : le
  changement attend alors sa fermeture.
- Le lanceur peut mettre quelques secondes à se redessiner, et certains déplacent ou retirent le
  raccourci. À vérifier sur téléphone.

## Onglet Jeux (parties libres)

- `ui/GamesScreen.kt` : choix du niveau, « Série au hasard » (parmi les 11 jeux, quels que soient
  les jeux cochés dans Limites) ou un seul défi d'un jeu choisi (`freePlayRules`). Temps du niveau.
- Son niveau est `Settings.freePlayDifficulty` (clé `free_play_difficulty`), distinct de
  `puzzleDifficulty` : le changer ne touche pas au niveau des modes.
- `FreePlayScreen` s'affiche en plein écran par-dessus les onglets (`AppActivity`). Réussite :
  « Bravo ! » puis Rejouer ou Retour ; erreur ou temps écoulé : nouvelle série. Aucun effet sur
  les limites, le verrou du mode jeu, les bonus ni les statistiques.

## Données et confidentialité

- Le service ne lit **jamais le texte affiché**, seulement les noms de paquets et identifiants
  techniques de vues. Gardez cette promesse : elle est affichée dans l'appli et sur le site.
- Réglages : DataStore `settings`. Statistiques : DataStore `stats`, une chaîne par jour
  (`"20435|YOUTUBE=1260000,INSTAGRAM=1020000|3"`, plus `"|180000"` si du temps a été gagné aux
  mini-jeux), 30 jours gardés. Sauvegarde toutes les 30 s
  si quelque chose a changé, et à chaque blocage.
- `allowBackup="false"` : rien ne part dans les sauvegardes Google.
- Réseau : uniquement `api.github.com/repos/TartexFumex/antiscroll/releases/latest` à l'ouverture
  de l'appli, puis le téléchargement de l'APK si l'utilisateur accepte.

## Mise à jour intégrée

`UpdateController` (dans `core/`, testé) est une petite machine à états :
`None → Available → Downloading → (NeedsPermission →) Installing → None` ou `Failed`.
`GithubUpdates` (dans `data/`) en fournit l'implémentation Android. L'APK signé est préféré à un
APK `-debug` dans les assets de la release. Le contrôleur est un singleton de processus
(`GithubUpdates.controller`) pour survivre à la rotation de l'écran et recevoir le résultat
d'installation dans `InstallResultReceiver`.

Si vous renommez le dépôt GitHub, mettez à jour `GithubUpdates.LATEST_URL` : sinon les appli
installées ne verront plus les nouvelles versions.

## Tests

| Fichier | Ce qu'il couvre |
|---|---|
| `core/*Test.kt` | logique pure, horloge simulée : détection, sessions, hardcore, vidéos envoyées, mises à jour |
| `data/SettingsTest.kt` | conversion `Settings` → `Limits` |
| `core/puzzle/*Test.kt` | génération des casse-têtes sur 500 tirages, règles de série, verrou |
| `service/*Test.kt` | le vrai service sous Robolectric : écran et horloge simulés → gestes et écran de blocage |
| `ui/PuzzleScreenTest.kt` | les casse-têtes joués au doigt, erreur, minute écoulée |
| `ui/ScreensTest.kt`, `ui/UpdateBannerTest.kt` | écrans Compose rendus avec Robolectric (pas de téléphone) |

Non couvert : `GithubUpdates` et le vrai comportement de
YouTube / Instagram. Ces parties se vérifient sur un téléphone.

## Limites connues et dette

- La détection dépend d'identifiants internes : une mise à jour de YouTube ou d'Instagram peut
  la casser sans prévenir.
- Les gestes BACK/HOME et leurs délais (400 ms, 300 ms) sont réglés à l'œil sur quelques
  téléphones.
- Le brief initial prévoyait Room ; le projet utilise uniquement DataStore.
