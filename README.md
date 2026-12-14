# Antiscroll

Appli Android qui limite le scroll de vidéos courtes (YouTube Shorts, Instagram Reels, TikTok) :
après la durée de session choisie, un écran de blocage avec compte à rebours s'affiche et renvoie à l'accueil.

## Site de présentation

Le dossier `docs/` contient le site statique publié sur GitHub Pages : https://tartexfumex.github.io/antiscroll/
(réglage : Settings › Pages › Deploy from a branch › `main` › `/docs`).

## Structure

- `core/` : logique pure Kotlin, testée sans téléphone
  - `FeedDetector` : décide si l'écran est un flux de vidéos courtes (identifiants de vues, heuristique de secours)
  - `DetectionRules` : identifiants de vues par appli, à mettre à jour si une appli change
  - `SessionTracker` : compte le temps, alerte à 80 %, bloque, gère la pause et le plafond quotidien
- `service/` : `AntiscrollService` (service d'accessibilité), `BlockOverlay` (écran de blocage), notifications
- `data/` : réglages (DataStore)
- `ui/` : écrans Compose (Accueil, Apps, Limites, écran de blocage)

## Commandes

```
./gradlew testDebugUnitTest   # tests automatisés
./gradlew lintDebug           # analyse statique
./gradlew assembleDebug       # APK : app/build/outputs/apk/debug/app-debug.apk
```

La CI GitHub Actions (`.github/workflows/android.yml`) lance les trois à chaque push.

## Installer sur un téléphone

1. Installer l'APK, ouvrir Antiscroll.
2. « Ouvrir les réglages d'accessibilité » › Antiscroll › activer.
   Si Android refuse (paramètre restreint) : Réglages › Applis › Antiscroll › menu ⋮ › Autoriser les paramètres restreints.
3. L'onglet Accueil affiche la détection en direct et les identifiants de vues vus, utiles pour ajuster `DetectionRules`.

## Licence

MIT, voir `LICENSE`. Projet créé par Matthieu Bricaud (@TartexFumex), contributions bienvenues.
