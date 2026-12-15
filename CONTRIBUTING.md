# Contribuer à Antiscroll

Merci ! Lisez d'abord le [README](README.md) (installation, commandes) puis
[ARCHITECTURE.md](ARCHITECTURE.md) (fonctionnement).

## Déroulé d'une modification

1. Créez une branche depuis `main`.
2. Faites le changement. Toute logique de décision va dans `core/`, avec l'heure en paramètre,
   et s'accompagne d'un test.
3. Vérifiez en local :
   ```
   ./gradlew testDebugUnitTest lintDebug assembleDebug
   ```
4. Si le changement touche la détection, les gestes ou l'écran de blocage, essayez-le sur un vrai
   téléphone avec les vraies applis : les tests ne simulent pas YouTube ni Instagram.
5. Ouvrez une pull request vers `main`. La CI doit être verte.
6. **La fusion publie une release** que les utilisateurs se verront proposer à l'ouverture de
   l'appli. Ne fusionnez que ce qui est prêt à être distribué.

## Règles du projet

- **Pas de lecture de contenu.** Le service ne lit que les noms de paquets et identifiants de
  vues, jamais le texte affiché. Pas de collecte, pas de serveur, pas d'analytics.
- **Pas de contournement facile.** Pendant la pause, l'écran de blocage peut renvoyer à l'accueil
  du téléphone, mais le flux reste fermé jusqu'à la fin de la pause ; c'est voulu.
- **Tests obligatoires** pour tout changement de comportement, et tous les tests verts. On ne
  désactive pas un test pour faire passer la CI.
- Identifiants de vues : uniquement dans `core/DetectionRules.kt`, avec un commentaire qui dit
  à quel écran ils correspondent et s'ils ont été vérifiés sur téléphone.
- Langue : l'appli, les commentaires, les messages de commit et la doc sont en français.
- Style : conventions Kotlin officielles (`kotlin.code.style=official`), formatage d'Android Studio.

## Cas fréquents

### YouTube ou Instagram a changé, la détection ne marche plus

1. Ouvrez l'écran concerné sur le téléphone, puis
   `adb shell uiautomator dump /sdcard/ui.xml && adb pull /sdcard/ui.xml`.
2. Cherchez les `resource-id` propres à cet écran (ex. `com.instagram.android:id/clips_…`).
3. Ajoutez-les à la bonne liste de `DetectionRules` (gardez les anciens tant que des
   téléphones ont l'ancienne version de l'appli).
4. Ajoutez un cas dans `FeedDetectorTest`.

### Ajouter une appli surveillée

1. Une entrée dans `MonitoredApp` (nom, nom du flux, paquets Android).
2. Ses règles dans `DetectionRules.DEFAULT`.
3. Son logo (`res/drawable/logo_*.xml`) et sa couleur dans `ui/Theme.kt` (`logoRes`, `brandColor`).
4. Le nom de paquet dans `res/xml/accessibility_service.xml` n'est pas nécessaire : le service
   écoute toutes les applis et filtre lui-même.
5. Des tests dans `FeedDetectorTest`.

### Ajouter un réglage

1. Un champ dans `Settings` avec sa valeur par défaut, une clé dans `SettingsRepository.K`, sa
   lecture et son écriture.
2. Si le tracker l'utilise : un champ dans `Limits` et la conversion dans `Settings.toLimits()`.
3. Le contrôle dans `LimitsScreen`, et des tests dans `SettingsTest` et `ScreensTest`.
