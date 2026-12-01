# Le Réacteur Stellaire : combustibles, pièces de coque, événements et écran

[← Sommaire de l'API](README.md)

Depuis le lot A5 (API 0.10.0), un addon peut ajouter au Réacteur Stellaire :

| Quoi | Comment | Classe |
|---|---|---|
| Un combustible (une cellule) | Le registre `piko:reactor_fuel` | `fr.piko.api.reactor.ReactorFuel` |
| Une pièce de coque | Le registre `piko:reactor_modifier` et le crochet `PikoReactors` | `fr.piko.api.reactor.ReactorModifier` |
| Une règle de jeu à chaque tick | L'événement `ReactorTickEvent` | `fr.piko.api.reactor.ReactorTickEvent` |
| Des boutons sur l'écran | L'événement `ReactorButtonEvent` | `fr.piko.api.reactor.ReactorButtonEvent` |
| Un morceau d'écran | `PikoReactorScreens` (côté client) | `fr.piko.api.client.ReactorScreenExtension` |

Rien ne change pour un réacteur qui ne contient rien d'un addon : même production, même écran, mêmes sauvegardes.

## Rappel : comment le réacteur produit

- Le réacteur est un cube creux de 3 à 9 de côté. Sa **chambre** est l'intérieur vide, de côté `n` = côté − 2 (1 à 7).
- Une cellule brûle `round(2400 / (n + 3)) × duration` ticks.
- La production vaut `floor(base × n² × energy)` FE/t. `base` vient de la configuration de Piko (100 000 FE/t par défaut).
  Un 3×3×3 à cellule de fusion produit donc 100 kFE/t, et un 9×9×9 en produit 4,9 MFE/t.
- La vapeur des ports thermiques est multipliée par `steam`.
- Une cellule ne s'use que de ce qu'on prend : la part de la production que la réserve accepte, ou la part de la vapeur donnée
  aux ports (des deux, la plus grande). Réserve pleine et rien à donner, le réacteur est **en veille** : `isRunning()` vaut
  `false`, `burningFuel()` vaut `null` et la cellule ne bouge pas. Une demande (de la place, un port thermique ou à plasma)
  le rallume.

## 1. Les combustibles : `piko:reactor_fuel`

```java
public record ReactorFuel(Supplier<? extends ItemLike> item, double energy, double steam, double duration)
```

Les trois facteurs sont strictement positifs et finis. La case du contrôleur accepte tout objet qui a un combustible.

```java
public static final DeferredRegister<ReactorFuel> FUELS = DeferredRegister.create(PikoRegistries.REACTOR_FUEL_KEY, MODID);
public static final DeferredHolder<ReactorFuel, ReactorFuel> PIKOIUM_CELL_FUEL =
        FUELS.register("pikoium_cell", () -> new ReactorFuel(MyItems.PIKOIUM_CELL, 4, 1, 1));
```

- Les combustibles de Piko sont sous les clés de `PikoReactorFuels` :
  - `FUSION_CELL` vaut ×1 en tout ;
  - `DEUTERIUM_FUSION_CELL` vaut ×1,5 en énergie et en vapeur, et ×2 en durée.
- `ReactorFuel.of(ItemStack)` rend le combustible d'un objet, s'il en a un.
- Le contrôleur sauvegarde l'**identifiant** du combustible qui brûle. Si l'addon est retiré, la cellule en cours finit avec les
  valeurs de la cellule de fusion. L'identifiant est gardé : remis, l'addon retrouve sa cellule.

## 2. Les pièces de coque : `piko:reactor_modifier`

```java
public record ReactorModifier(Supplier<? extends Block> block)
```

Un bloc qui a une pièce de coque remplace une carcasse n'importe où dans la **coque** du cube : faces, arêtes, coins. Le
réacteur se forme avec lui, et il compte ses pièces :

```java
int stabilizers = view.modifierCount(MY_STABILIZER_KEY);
List<BlockPos> where = view.modifierPositions(MY_STABILIZER_KEY);
```

Une pièce de coque **dans la chambre** reste un bloc qui l'encombre : le réacteur n'est pas formé et l'écran dit « chambre pas
vide ».

Le réacteur se revérifie toutes les 5 secondes. Pour qu'il voie tout de suite qu'une pièce est posée ou cassée, le bloc appelle
`PikoReactors.hullChanged` :

```java
public class StabilizerBlock extends Block {
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        PikoReactors.hullChanged(level, pos, oldState, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        super.onRemove(state, level, pos, newState, moved);
        PikoReactors.hullChanged(level, pos, state, newState);
    }
}
```

`hullChanged` n'agit que si le **bloc** change, pas quand seul son état change.

## 3. Chaque tick : `ReactorTickEvent`

L'événement part sur `NeoForge.EVENT_BUS`, **côté serveur**, à chaque tick d'un réacteur **formé**. Il est posté après le
chargement d'une cellule, et avant que l'énergie entre dans la réserve.

| Méthode | Effet |
|---|---|
| `view()` | Le réacteur en lecture (`ReactorView`, voir plus bas). |
| `production()` / `setProduction(long)` | Les FE de ce tick. Ils valent la production de Piko quand le réacteur tourne, 0 sinon (sans cellule, en pause, en veille). Piko borne la valeur entre 0 et `Integer.MAX_VALUE` (`ReactorTickEvent.clamp`). La cellule s'use de la part de ces FE que la réserve prend ; une production nulle use un tick entier. |
| `setScreenValue(Holder<GuiValueType>, int)` | Pose une valeur d'écran d'addon (registre `piko:gui_value`) pour ce tick. |
| `loseCell()` | La cellule en cours s'arrête à ce tick, sans énergie. La suivante se charge au tick d'après. |
| `pause(int ticks)` | Le réacteur ne brûle rien pendant ce temps et garde ses cellules. La pause est sauvegardée ; de deux pauses, la plus longue gagne. |

`ReactorView` donne à lire :

- `level()`, `pos()`, `isFormed()` ;
- `side()` : le côté, de 3 à 9 ;
- `isRunning()` : une cellule brûle et quelqu'un prend (de la place dans la réserve, de la vapeur donnée) ; `false` en veille ;
- `burningFuel()` : le combustible qui brûle, ou `null` ;
- `loadedFuel()` : une copie de la case ;
- `modifierCount(key)` et `modifierPositions(key)` ;
- `baseProduction()` : la production de Piko avant les écouteurs.

Les valeurs d'écran d'un tick remplacent celles du tick d'avant. Une valeur que personne ne pose vaut 0.

## 4. Les boutons : `ReactorButtonEvent`

L'écran envoie un bouton par `ReactorScreenView.sendButton(id)`. Le serveur poste alors un `ReactorButtonEvent`, avec
`view()`, `player()` et `id()`.

- Les identifiants à partir de `ReactorButtonEvent.FIRST_ADDON_ID` (1000) sont aux addons. Ceux d'avant sont à Piko.
  `sendButton` refuse un identifiant plus petit.
- Choisissez des identifiants propres à votre addon, car deux addons peuvent être installés ensemble.
- L'écouteur qui reconnaît son bouton appelle `setHandled()`.

## 5. Le morceau d'écran : `ReactorScreenExtension`

Côté client, un addon enregistre ses extensions dans `FMLClientSetupEvent` :

```java
PikoReactorScreens.register(ResourceLocation.fromNamespaceAndPath(MODID, "stability"), new StabilityPanel());
```

Le panneau se comporte ainsi :

- **Place.** Il se met à droite de l'écran du réacteur, avec le style ardoise des écrans de Piko et un liseré cyan.
- **Ouverture.** Quand au moins une extension se montre (`visible`), il sort en glissant de sous le bord droit et s'ouvre en
  fondu, en six ticks environ. Il se replie de la même façon quand plus aucune ne se montre.
- **Empilement.** Les extensions visibles sont empilées de haut en bas, dans l'ordre de leur identifiant, à 4 pixels l'une de
  l'autre.
- **JEI.** JEI laisse la place au panneau.
- **Sans extension visible.** L'écran est exactement celui de Piko.

| Méthode | Rôle |
|---|---|
| `visible(view)` | Relu à chaque tick de l'écran. |
| `width()`, `height()` | La taille en pixels, sans la marge du panneau. |
| `render(g, view, x, y, mouseX, mouseY, partialTick)` | Dessine l'extension, coin haut gauche en (`x`, `y`). La souris est en coordonnées de l'écran. |
| `mouseClicked(view, mouseX, mouseY, button)` | Un clic, en coordonnées relatives au coin. Rend `true` s'il est pris. |
| `tooltip(view, mouseX, mouseY)` | La bulle, en coordonnées relatives au coin. |

Les clics et les bulles n'arrivent qu'une fois le panneau ouvert.

`ReactorScreenView` (côté client) donne :

- `value(Holder<GuiValueType>)` : une valeur du menu, de Piko ou d'un addon ;
- `burningFuel()` ;
- `loadedFuel()` ;
- `sendButton(id)`.

## 6. L'état propre de l'addon

Le contrôleur est un `BlockEntity` : un addon y range son état dans une **pièce jointe de données** de NeoForge. Elle est
sauvegardée avec le bloc, sans toucher au code de Piko.

```java
public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MODID);
/** La stabilite du reacteur, en dixiemes de pourcent (1000 = 100 %). */
public static final Supplier<AttachmentType<Integer>> STABILITY = ATTACHMENTS.register("stability",
        () -> AttachmentType.builder(() -> 1000).serialize(Codec.INT).build());
/** La puissance voulue, de 25 a 100 %. */
public static final Supplier<AttachmentType<Integer>> POWER = ATTACHMENTS.register("power",
        () -> AttachmentType.builder(() -> 100).serialize(Codec.INT).build());
```

Lisez et écrivez par `view.level().getBlockEntity(view.pos())`, puis appelez `setChanged()` après un `setData`.

## 7. Exemple complet : l'instabilité de PikoFarmAddon

Cet exemple reprend la section 10 de la conception de PikoFarmAddon :

- une cellule de Pikoium produit ×4 ;
- la stabilité baisse avec la taille et la puissance, et remonte avec les stabilisateurs ;
- sous 30 %, un avertissement ; sous 10 %, un arrêt d'urgence : la cellule est perdue et le réacteur s'arrête 5 minutes ;
- l'écran montre une jauge et deux boutons de puissance.

**Les registres** (côté commun) :

```java
public static final DeferredHolder<ReactorFuel, ReactorFuel> PIKOIUM_FUEL =
        FUELS.register("pikoium_cell", () -> new ReactorFuel(FarmItems.PIKOIUM_CELL, 4, 1, 1));
public static final DeferredHolder<ReactorModifier, ReactorModifier> STABILIZER =
        MODIFIERS.register("stabilizer", () -> new ReactorModifier(FarmBlocks.STABILIZER));
public static final DeferredHolder<GuiValueType, GuiValueType> STABILITY_VALUE =
        GUI_VALUES.register("reactor_stability", GuiValueType::new);
public static final DeferredHolder<GuiValueType, GuiValueType> POWER_VALUE =
        GUI_VALUES.register("reactor_power", GuiValueType::new);
public static final int BUTTON_POWER_DOWN = 1000 + 731, BUTTON_POWER_UP = 1000 + 732;
```

**La règle**, à brancher sur `NeoForge.EVENT_BUS` côté serveur :

```java
@SubscribeEvent
public static void onReactorTick(ReactorTickEvent event) {
    ReactorView view = event.view();
    if (view.burningFuel() == null || !view.burningFuel().is(PIKOIUM_FUEL.getKey())) {
        return; // un reacteur sans Pikoium ne change pas
    }
    BlockEntity controller = view.level().getBlockEntity(view.pos());
    int power = controller.getData(POWER);
    int stability = controller.getData(STABILITY);
    // la puissance reglee reduit la production ; la stabilite derive vers sa cible
    event.setProduction(event.production() * power / 100);
    int target = Math.min(1000, 1000 - view.side() * 40 - power * 4 + view.modifierCount(STABILIZER.getKey()) * 60);
    stability += Integer.signum(target - stability);
    controller.setData(STABILITY, stability);
    controller.setChanged();
    if (stability < 100) {
        event.loseCell();        // arret d'urgence : la cellule est perdue...
        event.pause(5 * 60 * 20); // ...et le reacteur s'arrete 5 minutes ; jamais d'explosion
        controller.setData(STABILITY, 1000);
    }
    event.setScreenValue(STABILITY_VALUE, stability);
    event.setScreenValue(POWER_VALUE, power);
}

@SubscribeEvent
public static void onReactorButton(ReactorButtonEvent event) {
    if (event.id() != BUTTON_POWER_DOWN && event.id() != BUTTON_POWER_UP) {
        return;
    }
    BlockEntity controller = event.view().level().getBlockEntity(event.view().pos());
    int step = event.id() == BUTTON_POWER_UP ? 25 : -25;
    controller.setData(POWER, Math.clamp(controller.getData(POWER) + step, 25, 100));
    controller.setChanged();
    event.setHandled();
}
```

**L'écran**, côté client :

```java
public final class StabilityPanel implements ReactorScreenExtension {
    private final SmoothValue gauge = new SmoothValue(0.3f, false);

    @Override
    public boolean visible(ReactorScreenView view) {
        // la cellule brule, ou attend dans la case : entre deux cellules et pendant l'arret d'urgence, le panneau reste ouvert
        boolean pikoium = view.burningFuel() != null && view.burningFuel().is(PIKOIUM_FUEL.getKey())
                || ReactorFuel.of(view.loadedFuel()).filter(fuel -> fuel.is(PIKOIUM_FUEL.getKey())).isPresent();
        gauge.tick(view.value(STABILITY_VALUE)); // relu a chaque tick : la jauge glisse
        return pikoium;
    }

    @Override public int width() { return 72; }
    @Override public int height() { return 40; }

    @Override
    public void render(GuiGraphics g, ReactorScreenView view, int x, int y, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        g.drawString(font, Component.translatable("gui.pikofarm.reactor.stability"), x, y, PikoGui.TEXT_DIM, false);
        float fraction = gauge.get(partialTick) / 1000f;
        int color = fraction < 0.3f ? PikoGui.RED : PikoGui.ACCENT;
        g.fill(x, y + 11, x + 72, y + 17, PikoGui.SLOT);
        g.fill(x, y + 11, x + Math.round(72 * fraction), y + 17, color);
        PikoGui.button(g, x, y + 24, 16, 14, true, inside(mouseX - x, mouseY - y - 24));
        PikoGui.button(g, x + 56, y + 24, 16, 14, true, inside(mouseX - x - 56, mouseY - y - 24));
        g.drawCenteredString(font, view.value(POWER_VALUE) + " %", x + 36, y + 27, PikoGui.TEXT);
    }

    private static boolean inside(int mx, int my) {
        return mx >= 0 && mx < 16 && my >= 0 && my < 14;
    }

    @Override
    public boolean mouseClicked(ReactorScreenView view, double mouseX, double mouseY, int button) {
        if (inside((int) mouseX, (int) mouseY - 24)) {
            view.sendButton(BUTTON_POWER_DOWN);
            return true;
        }
        if (inside((int) mouseX - 56, (int) mouseY - 24)) {
            view.sendButton(BUTTON_POWER_UP);
            return true;
        }
        return false;
    }
}
```

Les textes passent par des clés de traduction, en français et en anglais (voir [Les textes en deux langues](textes.md)).

## Pièges

- **Pas d'explosion, pas de dégâts.** Piko vise les serveurs multijoueurs : un réacteur d'addon ne casse aucun bloc et ne blesse personne.
  Un arrêt d'urgence passe par `loseCell()` et `pause(...)`.
- **L'écouteur est côté serveur.** `ReactorTickEvent` et `ReactorButtonEvent` ne partent que sur le serveur. Le client ne voit que
  les valeurs d'écran posées par `setScreenValue`.
- **Les boutons sous 1000** sont à Piko : `sendButton` les refuse. Un identifiant pris par un autre addon reçoit les deux
  traitements. Tirez un décalage propre à votre addon.
- **La production est bornée** entre 0 et `Integer.MAX_VALUE`. Une production négative ne retire pas d'énergie, et la réserve
  ne prend que ce qui y tient.
- **Pas de valeur d'écran posée, pas de valeur.** Une valeur d'écran non posée pendant un tick retombe à 0. Posez-la à chaque tick,
  même quand elle ne change pas.
- **Une pièce de coque sans `hullChanged`** n'est vue qu'à la revérification suivante, jusqu'à 5 secondes plus tard.
- **`burningFuel()` est nul entre deux cellules.** Il l'est aussi quand la réserve est pleine et pendant une pause. Une extension
  qui ne regarde que lui se replie et se rouvre à chaque cycle, et disparaît pendant l'arrêt d'urgence. Regardez aussi
  `loadedFuel()`.
- **L'extension est relue à chaque tick.** `visible` doit rester légère : pas de recherche dans le monde, seulement les valeurs de la
  vue.
- **Un rappel qui lève une exception** ne fait pas planter l'écran : Piko l'écrit une fois au journal et l'extension prend le repli de cette méthode : cachée, rien dessiné, clic refusé ou pas de bulle ([les erreurs d'un addon](erreurs.md)).
