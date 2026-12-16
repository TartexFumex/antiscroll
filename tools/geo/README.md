# Données des jeux de géographie

Tout est embarqué dans l'APK : aucun accès réseau pendant le jeu.

| Fichier | Source | Licence |
| --- | --- | --- |
| `app/src/main/assets/world.txt` | Natural Earth 1:110m via le paquet npm `world-atlas` | données dans le domaine public, paquet ISC (`licenses/world-atlas-ISC.txt`) |
| `app/src/main/assets/flags/*.webp` | paquet npm `flag-icons` (format 4:3) | MIT (`licenses/flag-icons-MIT.txt`) |

Les noms français et les niveaux (tier 1 à 3) sont tenus à la main dans
`core/puzzle/Countries.kt`, avec le centre de chaque pays (`CENTERS`, copié de `world.txt`).

## Régénérer

```sh
mkdir /tmp/geo && cd /tmp/geo && npm init -y && npm i world-atlas flag-icons i18n-iso-countries topojson-client d3-geo
node <dépôt>/tools/geo/map.mjs <dépôt>/app/src/main/assets/world.txt
# Drapeaux : codes séparés par des virgules, rendus par Playwright puis convertis en WebP (qualité 88).
node <dépôt>/tools/geo/flags.js FR,DE,... /tmp/flagpng
python3 -c "from PIL import Image;import os;[Image.open('/tmp/flagpng/'+f).convert('RGB').save('<dépôt>/app/src/main/assets/flags/'+f[:-4]+'.webp',quality=88,method=6) for f in os.listdir('/tmp/flagpng')]"
```

Projection Natural Earth, Antarctique retirée, carte de 1000 unités de large, coordonnées
arrondies à l'entier. Format décrit dans `core/puzzle/WorldMap.kt`.
