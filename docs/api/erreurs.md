# Les erreurs d'un addon

[← Sommaire de l'API](README.md)

Depuis le lot A8 (API 0.17.0), quand Piko appelle le code d'un addon dans ses propres boucles, une exception de cet addon ne fait
plus planter le serveur ni l'écran. Piko l'attrape, l'écrit au journal, prend une valeur de repli et passe au rappel suivant.

Un rappel de registre tourne pour tous les joueurs, tous les chats ou tous les outils, même quand l'addon n'y est pour rien. Sans
cette protection, une seule erreur d'un addon arrêtait le serveur à chaque démarrage.

## 1. Ce que Piko attrape

| Rappel | Appelé | Repli |
|---|---|---|
| `InfusionEffect` (`onDrops`, `breakSpeed`, `attributes`, `inventoryTick`) | pour chaque outil ou armure qui a l'imprégnation | l'effet suivant tourne |
| `NovaModuleEffect.drawing` | à chaque tour de l'armure, pour un module installé | vrai : le module paie son coût, comme par défaut |
| `NovaModuleEffect.tick` | à chaque tour de l'armure, pour chaque joueur | le module suivant tourne |
| `PikoCatUpgradeEffect.tick` | chaque seconde, pour chaque PikoCat | l'amélioration suivante tourne |
| `PikoCatUpgradeEffect.shoulderTick` | chaque seconde, pour chaque joueur | l'amélioration suivante tourne |
| `ForgeHeatSource.BlockHeater.heaters` | à chaque calcul de chaleur d'une forge | 0 chauffage pour ce bloc |
| `AstrolabeAim.aim` | après une recherche réussie de l'astrolabe | la position trouvée, telle quelle |
| un modificateur de butin sur `piko:boss_rewards/…` | au tirage de la part de chaque participant | aucun objet de la table pour ce joueur ; il garde son XP et son progrès, et les autres reçoivent leur part |
| `ReactorScreenExtension` (`visible`, `width`, `height`, `render`, `mouseClicked`, `tooltip`) | `visible`, `width` et `height` à chaque tick de l'écran du réacteur, `render` et `tooltip` à chaque image, `mouseClicked` au clic | cachée, taille 1, rien dessiné, clic refusé, pas de bulle |
| le fournisseur de `CodexTextArgs` | à l'ouverture d'un chapitre du Codex | aucun argument : le texte garde ses `%s` |

Le stockage et l'autocraft protègent leurs appels depuis les lots A3b et A3c : un stockage, un disque, un motif ou un adaptateur
de machine qui lève une exception est écarté. Leur journal est plus court : il écrit l'erreur sans sa pile, et le contenu d'un disque
illisible est signalé à chaque chargement.

Piko attrape les `RuntimeException` et les `LinkageError`. Une `LinkageError` arrive par exemple quand un rappel utilise une classe
d'une dépendance facultative absente (`NoClassDefFoundError`). Les autres `Error` (`AssertionError`, `OutOfMemoryError`,
`StackOverflowError`) ne sont pas attrapées.

## 2. Le journal

Le premier échec écrit un avertissement, avec la pile de l'exception :

```
[Server thread/WARN] [fr.pi.ad.AddonCalls/]: Rappel d'addon com.exemple.monaddon.CapeEffect (tick) ignore
java.lang.IllegalStateException: ...
```

Le journal nomme la classe du rappel et la méthode appelée. Les échecs suivants de la même classe, à la même méthode, n'écrivent
rien jusqu'au prochain lancement du jeu ou du serveur (quitter un monde solo et le rouvrir ne compte pas) : un rappel qui échoue à
chaque tick ne remplit pas le journal. Deux entrées qui partagent la même classe d'effet n'ont donc qu'un avertissement à elles
deux. Un rappel écrit en lambda apparaît sous un nom comme `MonAddon$$Lambda/0x…` : la pile dit où il est écrit. Le rappel n'est pas désactivé. Il est
rappelé la fois suivante, et s'il réussit, il refait son travail.

Pour un modificateur de butin, le journal nomme la table (`butin piko:boss_rewards/archon`), une fois par table : si deux
modificateurs de la même table lèvent, seul le premier est écrit. La pile montre le modificateur en cause.

## 3. Ce que Piko n'attrape pas

Le code que l'addon fait tourner lui-même reste sous sa responsabilité, comme pour tout mod de Minecraft :

- ses blocs, entités de bloc et objets, y compris les machines qui héritent des classes de base de Piko ([les machines](machines.md)) ;
- ses menus et écrans, y compris ceux qui héritent des bases d'écran de Piko ([les écrans](ecrans.md)) ;
- ses écouteurs d'événements, y compris ceux de Piko (`ReactorTickEvent`, les événements du réseau) : NeoForge les appelle
  directement ;
- les modificateurs de butin sur les autres tables, comme le butin d'un monstre : NeoForge les tire.

Une exception là fait ce qu'elle fait dans Minecraft : le serveur s'arrête avec un rapport de plantage qui nomme votre code.

## 4. Les pièges

- **Un rappel interrompu garde ce qu'il a déjà fait.** Un `attributes` qui lève après avoir ajouté un modificateur laisse ce
  modificateur. Un `render` qui lève après un `pose().pushPose()` ou un `enableScissor` laisse la pile de l'écran décalée. Mettez le
  `popPose()` et le `disableScissor()` dans un `finally`.
- **Un seul avertissement par lancement.** Pour voir chaque échec pendant le développement, attrapez l'exception vous-même dans votre
  rappel et journalisez-la.
- **Le repli n'est pas une fonction.** Ne levez pas une exception exprès pour obtenir le repli : rendez la valeur voulue.
- **Testez vos rappels.** Un GameTest qui appelle votre rappel avec un vrai joueur ou un vrai chat trouve l'erreur avant les
  joueurs. Piko teste ces protections avec des rappels qui lèvent toujours (`AddonFaultGameTests`).
