# Antiscroll

Appli Android qui limite le scroll de vidéos courtes (YouTube Shorts, Instagram Reels, TikTok).
Après la durée de session choisie, elle ferme le flux et affiche un écran de blocage avec compte à
rebours. Un mode « hardcore » ferme le flux dès qu'il s'ouvre.

- Site de présentation : https://tartexfumex.github.io/antiscroll/ (dossier `docs/`)
- Téléchargement : [dernière release](https://github.com/TartexFumex/antiscroll/releases/latest)
- Fonctionnement interne : [ARCHITECTURE.md](ARCHITECTURE.md)
- Contribuer : [CONTRIBUTING.md](CONTRIBUTING.md)

Tout reste sur le téléphone : pas de compte, pas de serveur. Le seul accès réseau est la
vérification de mise à jour sur GitHub à l'ouverture de l'appli.

---

## Démarrer en tant que développeur

### Prérequis

| Outil | Version | Remarque |
|---|---|---|
| JDK | 17 | Temurin conseillé (comme la CI) |
| Android SDK | plateforme 35, build-tools récents | installé par Android Studio, ou en ligne de commande |
| Gradle | 8.14.3 | fourni par le wrapper `./gradlew`, rien à installer |
| Téléphone ou émulateur | Android 8.0 (API 26) ou plus | pour essayer l'appli pour de vrai |

Android Studio (Ladybug ou plus récent) ouvre le projet tel quel. En ligne de commande, indiquez
le SDK avec la variable `ANDROID_HOME` ou un fichier `local.properties` (ignoré par git) :

```
sdk.dir=/chemin/vers/android-sdk
```

### Commandes

```
./gradlew testDebugUnitTest   # tous les tests (JVM + Robolectric, sans téléphone)
./gradlew lintDebug           # analyse statique Android
./gradlew assembleDebug       # APK : app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug        # installe sur le téléphone branché (adb)
```

Un seul test : `./gradlew testDebugUnitTest --tests 'app.antiscroll.core.SessionTrackerTest'`.

Le premier lancement des tests Robolectric télécharge une image Android (~150 Mo). La propriété
`robolectric.dependency.repo.url` dans `app/build.gradle.kts` le fait passer par le miroir Google
de Maven Central, car Maven Central répond souvent « 429 Too Many Requests » aux machines de CI.

#### Si Gradle échoue avec « 429 » sur Maven Central

Ça arrive surtout sur des machines cloud. Créez `~/.gradle/init.d/maven-mirror.gradle.kts` :

```kotlin
val mirror = "https://maven-central.storage-download.googleapis.com/maven2/"
beforeSettings {
    pluginManagement.repositories.all {
        if (this is MavenArtifactRepository && url.toString().contains("repo.maven.apache.org")) setUrl(mirror)
    }
    dependencyResolutionManagement.repositories.all {
        if (this is MavenArtifactRepository && url.toString().contains("repo.maven.apache.org")) setUrl(mirror)
    }
}
```

### Essayer sur un téléphone

1. `./gradlew installDebug` (ou installer l'APK à la main), ouvrir Antiscroll.
2. « Ouvrir les réglages d'accessibilité » › Antiscroll › activer.
   Si Android refuse (« paramètre restreint ») : Réglages › Applis › Antiscroll › menu ⋮ ›
   Autoriser les paramètres restreints.
3. L'onglet Apps affiche la dernière détection du service (« En ce moment : Shorts, le temps
   compte », etc.), utile pour vérifier qu'un écran est bien reconnu.

Un APK debug et l'APK de la release ne sont pas signés avec la même clé : Android refuse de
passer de l'un à l'autre sans désinstaller d'abord.

Pour voir les identifiants de vues d'une appli (utile quand YouTube ou Instagram changent leurs
écrans et que la détection casse) : `adb shell uiautomator dump /sdcard/ui.xml && adb pull /sdcard/ui.xml`,
ou l'outil *Layout Inspector* d'Android Studio. Voir [ARCHITECTURE.md](ARCHITECTURE.md#détection).

---

## Intégration continue et publication

Deux workflows GitHub Actions, dans `.github/workflows/` :

| Workflow | Quand | Ce qu'il fait |
|---|---|---|
| `android.yml` | chaque push et pull request qui touche l'appli ou le build | tests, lint, APK debug (en artefact) |
| `release.yml` | chaque push sur `main` qui touche l'appli ou le build, ou lancement manuel | tests, lint, APK signé, release GitHub |

Les changements qui ne touchent que `docs/`, les `.md` ou les licences ne lancent ni CI ni release.

**Publier une version = fusionner une pull request dans `main`.** Il n'y a rien d'autre à faire.

- Version : `0.1.<numéro d'exécution du workflow>`, tag `v0.1.N`. Pour passer à `0.2`, changer
  `VERSION_BASE` dans `release.yml`. Le `versionCode` Android est le numéro d'exécution, il ne
  fait donc que croître.
- En local, la version est `0.1.0-dev` (variables `ANTISCROLL_VERSION_*` absentes).
- L'appli installée compare sa version à la dernière release GitHub à chaque ouverture et propose
  la mise à jour (voir `UpdateController`). Une release mal faite atteint donc les utilisateurs
  dès leur prochaine ouverture de l'appli.

### Signature

L'APK de release est signé si ces quatre secrets existent dans
Settings › Secrets and variables › Actions du dépôt :

| Secret | Contenu |
|---|---|
| `ANTISCROLL_KEYSTORE_BASE64` | le fichier keystore `.jks` encodé en base64 (`base64 -w0 release.jks`) |
| `ANTISCROLL_KEYSTORE_PASSWORD` | mot de passe du keystore |
| `ANTISCROLL_KEY_ALIAS` | alias de la clé |
| `ANTISCROLL_KEY_PASSWORD` | mot de passe de la clé |

Sans eux, la release publie un APK debug (nommé `…-debug.apk`).

**Ne perdez jamais le keystore.** Android n'installe une mise à jour que si elle est signée avec
la même clé : sans elle, tous les utilisateurs devraient désinstaller (et perdre leurs réglages et
statistiques) pour passer à une nouvelle clé. Gardez le `.jks` et ses mots de passe hors du dépôt,
dans un gestionnaire de mots de passe, avec une sauvegarde.

Pour signer à la main en local :

```
export ANTISCROLL_KEYSTORE_PATH=/chemin/release.jks
export ANTISCROLL_KEYSTORE_PASSWORD=… ANTISCROLL_KEY_ALIAS=… ANTISCROLL_KEY_PASSWORD=…
./gradlew assembleRelease
```

---

## Site de présentation

`docs/` contient un site statique (un seul `index.html`), publié par GitHub Pages
(Settings › Pages › Deploy from a branch › `main` › `/docs`). Pas d'étape de build : modifier
`docs/index.html` et fusionner suffit.

## Licence

MIT, voir `LICENSE`. Police Manrope sous licence OFL (`licenses/`). Projet créé par
Matthieu Bricaud (@TartexFumex), contributions bienvenues.
