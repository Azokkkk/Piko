# Publier Piko et PikoFarm sur Modrinth et CurseForge

Tout ce qu'il faut pour créer les deux projets sur chaque plateforme. Une fois les projets créés et les clés rangées dans GitHub, la CI (`.github/workflows/release.yml`) publie chaque nouvelle version toute seule, sur GitHub, Modrinth et CurseForge.

| Fichier | Sert à |
|---|---|
| `piko-icon.png`, `pikofarm-icon.png` | icônes 512×512 (Modrinth : 96 px au moins ; CurseForge : 400×400 au moins) |
| `piko.md`, `pikofarm.md` | descriptions, en anglais avec un résumé en français, à coller telles quelles (Markdown) |
| `galerie/` | les captures en PNG, pas suivies par git (`magick docs/images/X.webp galerie/X.png` pour les refaire) |

## 1. Modrinth (https://modrinth.com)

Pour chaque mod : *Create a project*, puis :

| Champ | Piko | PikoFarm |
|---|---|---|
| Nom, URL | Piko, `piko` | PikoFarm, `pikofarm` |
| Résumé | Industry and space exploration: machines, digital storage and autocrafting, modular armor, a reactor, bosses and the Stellaria dimension. | Addon for Piko: analyze a material, keep its DNA, copy it with raw matter. |
| Type, visibilité | Mod, *Public* | Mod, *Public* |
| Client, serveur | requis, requis | requis, requis |
| Catégories | Technology, Storage, Adventure, Equipment, Worldgen | Technology, Storage |
| Licence | *Custom* : `MIT (code), All Rights Reserved (assets)`, lien `https://github.com/Azokkkk/Piko/blob/main/ASSETS-LICENSE.md` | idem |
| Liens | source `https://github.com/Azokkkk/Piko`, tickets `https://github.com/Azokkkk/Piko/issues` | source `https://github.com/Azokkkk/Piko/tree/main/addons/pikofarm`, mêmes tickets |
| Description | `piko.md` | `pikofarm.md` |
| Icône, galerie | `piko-icon.png`, captures de `docs/images` (le WebP est accepté) | `pikofarm-icon.png`, une capture de laboratoire si tu en veux |

Le projet reste en brouillon jusqu'à la première version, puis passe en modération (quelques jours). La page *Settings* du projet donne son **ID** (8 caractères) : à noter.

Clé : *Settings → Personal access tokens → Create a token*, avec les droits **Create versions** et **Read projects**.

## 2. CurseForge (https://authors.curseforge.com)

Pour chaque mod : *Create project*, classe **Mods**, puis :

| Champ | Piko | PikoFarm |
|---|---|---|
| Nom | Piko | PikoFarm |
| Catégorie principale | Technology | Technology |
| Autres catégories | Storage, Armor/Tools/Weapons, World Gen, Adventure and RPG | Storage, Energy/Fluid/Item Transport si besoin |
| Licence | *Custom License* : le texte de `ASSETS-LICENSE.md` et un renvoi vers `LICENSE` | idem |
| Description | `piko.md` (éditeur en mode Markdown) | `pikofarm.md` |
| Logo, captures | `piko-icon.png`, `galerie/*.png` | `pikofarm-icon.png` |
| Liens | source et tickets GitHub, comme sur Modrinth | idem |

CurseForge relit chaque projet à la main avant de le rendre public. Le **Project ID** (un nombre) est affiché dans la colonne de droite de la page du projet. Si l'URL `piko` est déjà prise, note celle que CurseForge donne : PikoFarm en a besoin pour sa dépendance.

Clé : *Account → API tokens* (https://legacy.curseforge.com/account/api-tokens), *Generate Token*.

## 3. Brancher la CI

Les identifiants des projets sont publics, les clés sont secrètes : tape-les toi-même, ils ne doivent apparaître nulle part ailleurs.

```bash
gh variable set MODRINTH_PIKO_ID       -R Azokkkk/Piko --body "<ID Modrinth de Piko>"
gh variable set MODRINTH_PIKOFARM_ID   -R Azokkkk/Piko --body "<ID Modrinth de PikoFarm>"
gh variable set CURSEFORGE_PIKO_ID     -R Azokkkk/Piko --body "<Project ID CurseForge de Piko>"
gh variable set CURSEFORGE_PIKOFARM_ID -R Azokkkk/Piko --body "<Project ID CurseForge de PikoFarm>"
gh variable set CURSEFORGE_PIKO_SLUG   -R Azokkkk/Piko --body "piko"   # seulement si CurseForge a donné une autre URL
gh secret set MODRINTH_TOKEN   -R Azokkkk/Piko                         # colle la clé quand gh la demande
gh secret set CURSEFORGE_TOKEN -R Azokkkk/Piko
```

## 4. Envoyer les versions déjà publiées sur GitHub

Piko 1.0.0 et PikoFarm 0.5.3 sont déjà sur GitHub. Pour les envoyer sur les plateformes (Piko d'abord : PikoFarm dépend de lui) :

```bash
gh workflow run release.yml -R Azokkkk/Piko -f tag=piko-v1.0.0
gh workflow run release.yml -R Azokkkk/Piko -f tag=pikofarm-v0.5.3
```

Ensuite, chaque nouvelle étiquette `piko-vX.Y.Z` ou `pikofarm-vX.Y.Z` publie partout d'un coup.

## À vérifier avant

- Les règles des deux plateformes sur les ressources faites avec l'aide d'outils d'IA (voir `ASSETS-LICENSE.md`) et sur les bibliothèques incluses dans le jar (Ponder et Flywheel, sous leur propre licence).
- Ponder et Flywheel étant inclus, ne les déclare pas comme dépendances.
