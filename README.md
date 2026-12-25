<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHWorlds

*Les mondes du serveur : chargés au démarrage avec leurs règles, et des générateurs légers (vide, plat, vanilla réglable).*

<img src="https://img.shields.io/badge/Paper-26.4-f2a900?style=for-the-badge" alt="Paper 26.4"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale%20·%20Lobby-3aa655?style=for-the-badge" alt="SkyHand Opale · Lobby">

</div>

---

## Présentation

Chaque monde en plus du monde principal est décrit par un fichier `mondes/<nom>.yml` : son générateur, ses règles, son mode de jeu. SHWorlds les charge au démarrage, quand le monde principal naît, avant les plugins qui s'en servent. Les mondes de SuperiorSkyblock2 restent créés par lui.

Utilisé sur : **Opale · Lobby**.

## Les presets

Un preset dit ce que deviennent les **chunks neufs** d'un monde ; les chunks déjà générés ne bougent jamais. Ils sont dans `config.yml`, le staff en ajoute autant qu'il veut.

| Type | Ce qu'il fait |
|---|---|
| `vide` | Aucun bloc. Aucune étape de génération ne tourne (relief, surface, grottes, décorations, structures, créatures) ; un seul biome, `the_void` par défaut. |
| `plat` | Des couches de blocs posées depuis le bas du monde, et rien d'autre ; un seul biome. |
| `vanilla` | La génération du jeu, selon le type, la graine et les structures du monde ; grottes, décorations et créatures de génération se coupent une à une. |

Le monde principal prend un preset par `bukkit.yml` :

```yaml
worlds:
  spawn:
    generator: SHWorlds:vide
```

`SHWorlds` sans preset prend celui du fichier du monde. Un monde neuf en `vide` ou `plat` est créé avec le relief le plus léger (FLAT) : ses chunks vides se génèrent environ huit fois plus vite qu'avec le relief normal. `type: NORMAL` garde le ciel d'un monde normal (il s'assombrit sous la couche 63).

## Un monde

`plugins/SHWorlds/mondes/<nom>.yml`, toutes les options facultatives (une option absente n'est pas touchée) :

```yaml
preset: evenement
type: NORMAL
graine: 4617150093984333063
structures: true
difficulte: NORMAL
pvp: true
apparitions:
  monstres: false
  animaux: false
regles:
  random_tick_speed: 3
mode-de-jeu: SURVIVAL
```

Le mode de jeu est donné à l'arrivée dans le monde et à la connexion dans ce monde (sauf `shworlds.bypass.modedejeu`). Un plugin déclare un monde en déposant son fichier dans `mondes/` : c'est ainsi que SHEvenements déclare le monde partagé des fêtes. La liste complète des options est en tête de `config.yml`.

## Dépendances

Aucune.

## Commandes

| Commande | Alias | Description | Permission |
|---|---|---|---|
| `/shworlds list` | — | Les mondes : déclarés, chargés, preset, joueurs, chunks chargés. | `shworlds.admin.list` |
| `/shworlds info <monde>` | — | Fiche d'un monde : fichier, dossier, preset, graine, règles appliquées, joueurs, entités. | `shworlds.admin.info` |
| `/shworlds tp <monde> [joueur]` | — | Téléporte au point d'apparition du monde. | `shworlds.admin.tp` |
| `/shworlds load <monde>` | — | Charge tout de suite un monde déclaré qui ne l'est pas. | `shworlds.admin.load` |
| `/shworlds reload` | — | Relit les fichiers, charge les mondes nouveaux, réapplique les règles. Ne décharge jamais un monde ; dit ce qui attend un redémarrage. | `shworlds.admin.reload` |

`/shworlds` marche aussi depuis la console. Sans argument, il rappelle les sous-commandes que l'on a le droit d'utiliser.

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shworlds.admin` | Toute l'administration (parent des cinq permissions suivantes). | `op` |
| `shworlds.admin.list` | `/shworlds list`. | `op` |
| `shworlds.admin.info` | `/shworlds info`. | `op` |
| `shworlds.admin.tp` | `/shworlds tp`. | `op` |
| `shworlds.admin.load` | `/shworlds load`. | `op` |
| `shworlds.admin.reload` | `/shworlds reload`. | `op` |
| `shworlds.bypass.modedejeu` | Garde son mode de jeu dans un monde qui en impose un. | `op` |

## Configuration

Fichiers par défaut, avec des valeurs d'exemple. Cliquez sur un fichier pour l'ouvrir :

<pre>
plugins/SHWorlds/
├── <a href="src/main/resources/config.yml">config.yml</a>     presets, format des fichiers de mondes
├── <a href="src/main/resources/messages.yml">messages.yml</a>   messages du plugin
└── mondes/        un fichier par monde
</pre>

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le pom parent et les classes communes viennent de [SHSocle](https://github.com/CryLegende/SHSocle) : `mvn install` dans son dossier avant la première compilation.

Le jar est généré dans `target/`.

---

<div align="center">

<sub>Développé par <b>Cry_Legende</b> pour le serveur <b>SkyHand</b> · Tous droits réservés</sub>

</div>
