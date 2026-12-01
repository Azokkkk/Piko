# Les écrans de machine

Cette page explique comment écrire l'écran d'une machine d'addon qui ressemble à ceux de Piko : le même panneau « ardoise », les
mêmes cases, les mêmes jauges, avec en plus des onglets et des animations fluides. Les machines de Piko passent par ces mêmes
classes : `MachineMenu` hérite de `PikoMenu`, `MachineScreen` de `PikoScreen`, et les outils de dessin de Piko héritent de ceux de
l'API.

Une machine simple obtenue par `PikoMachines.processingMachine` a déjà l'écran de Piko. Cette page sert aux machines écrites sur
les classes de base (voir [Les machines de traitement](machines.md)).

## Ce qu'il faut

| Pièce | Côté | Classe de l'API |
|---|---|---|
| Le menu : les cases, l'inventaire du joueur, les valeurs d'écran, le Maj-clic, les pages | commun | `fr.piko.api.menu.PikoMenu` |
| Une case de machine, avec sa page et son rôle | commun | `fr.piko.api.menu.PikoSlot`, `fr.piko.api.menu.SlotSpec` |
| Les valeurs d'écran synchronisées | commun | `fr.piko.api.menu.GuiValueData`, `PikoGuiValueIds` |
| Les boutons de l'écran | commun | `fr.piko.api.menu.MenuButtonHost` |
| L'écran : le panneau, les cases colorées, les onglets, les valeurs lissées | client | `fr.piko.api.client.PikoScreen` |
| Les outils de dessin « ardoise » | client | `fr.piko.api.client.PikoGui` |
| Les animations | client | `fr.piko.api.client.SmoothValue`, `PikoAnimations` |
| Les bandes de palier | client | `fr.piko.api.client.TierBands`, `PikoGui.tierBand`, `PikoGui.tierTitle` |
| L'écriture des nombres et de l'énergie | commun | `fr.piko.api.text.Grouping`, `fr.piko.api.text.EnergyText` |

## Le menu : `PikoMenu`

```java
public abstract class PikoMenu extends AbstractContainerMenu {
    protected PikoMenu(MenuType<?> type, int containerId, BlockEntity host, GuiValueData values);

    public static <T> T hostAt(Inventory inventory, RegistryFriendlyByteBuf buf, Class<T> type);
    public BlockEntity blockEntity();
    public int value(Holder<GuiValueType> value);

    protected Slot addMachineSlot(IItemHandler items, SlotSpec spec);    // avant l'inventaire du joueur
    protected void addPlayerInventory(Inventory inventory, int offsetY); // x 8, y 84 + offsetY
    public int machineSlotCount();
    public List<SlotSpec> machineSlots();

    public int page();
    public void setPage(int page);              // ramenee dans [1, pages()]
    protected int pages();                       // la plus haute page des cases

    protected boolean moveToMachine(ItemStack stack); // Maj-clic : cartes d'abord, puis toutes les cases
    protected void outputTaken(Player player, ItemStack stack);
    protected boolean stillMatches();            // une condition de plus pour garder l'ecran ouvert
}
```

- **Les cases.** `addMachineSlot` pose une `PikoSlot` à la place que donne le `SlotSpec`. Une case `OUTPUT` refuse tout dépôt, même
  par Maj-clic. Une case dont l'inventaire implémente `SlotChangeListener` le prévient quand sa pile change en place.
- **Les pages.** Une case de page `n` (`SlotSpec.onPage(n)`) ne se voit et ne se clique que sur la page `n`. Une case de page 0 se
  voit toujours. Seul l'écran change la page : le serveur n'en a pas l'usage.
- **Les valeurs d'écran.** `GuiValueData.server(blockEntity)` côté serveur, `GuiValueData.client()` côté client. Elles transportent
  toutes les valeurs du registre `piko:gui_value`, celles de Piko comme celles des addons.
- **Les boutons.** `clickMenuButton(player, id)` va au bloc-entité s'il implémente `MenuButtonHost`.

### Les cartes d'amélioration

`SlotSpec.upgrade(index, type)` place la case d'une carte dans la colonne de droite (x `SlotSpec.UPGRADE_X`, 152), à la hauteur que
donne son `UpgradeType.slotY`. Les quatre cartes de Piko sont à 6 (éjection), 26 (vitesse), 46 (efficacité) et 66 (capacité). Une
carte d'addon choisit sa hauteur à l'enregistrement :

```java
TYPES.register("stability", () -> new UpgradeType(4, OptionalInt.of(86)));
```

Une carte sans `slotY` n'a pas de place dans la colonne : `SlotSpec.upgrade` lève une `IllegalArgumentException` qui le dit.

## L'écran : `PikoScreen`

```java
public abstract class PikoScreen<M extends PikoMenu> extends AbstractContainerScreen<M> {
    protected void setTabs(List<ScreenTab> tabs);          // l'onglet i montre la page i + 1
    protected SmoothValue smooth(Holder<GuiValueType> value, float rate, boolean snapDown);
    protected void renderMachineBg(GuiGraphics g, float partialTick, int mouseX, int mouseY); // panneau + cases
    protected void drawSlots(GuiGraphics g);
    protected int slotColor(int index, SlotSpec spec);    // sortie cyan, carte violette, sinon sombre
    protected void energyBar(GuiGraphics g, int x, int y, int w, int h, SmoothValue energy, float partialTick);
    protected boolean energyTooltip(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY);
}
```

- **Le fond.** `renderBg` est fixé par la base : elle dessine les onglets, puis appelle `renderMachineBg`, puis le trait de l'onglet
  choisi. Redéfinissez `renderMachineBg` pour ajouter vos jauges ; appelez `super` pour garder le panneau et les cases.
- **Les onglets.** Jusqu'à six onglets de 26 × 20 pixels sur un écran de 176 pixels, au-dessus du panneau. L'onglet choisi est un
  peu plus haut, et un trait cyan glisse sous lui d'un onglet à l'autre. Un clic sur un onglet change la page du menu, même quand la page
  de l'onglet n'a aucune case (`setTabs` le dit au menu par `setMinPages`) ; l'objet tenu ne tombe pas. Le nom de l'onglet survolé s'affiche en infobulle.
- **Les valeurs lissées.** `smooth(valeur, rate, snapDown)`, appelé dans le constructeur, donne une `SmoothValue` que la base avance
  à chaque tick vers la valeur du menu. `get(partialTick)` donne la valeur de l'image. Le premier tick prend la valeur d'un coup :
  à l'ouverture, une jauge ne monte pas depuis 0.

## Les outils de dessin : `PikoGui`

| Méthode | Dessin |
|---|---|
| `panel(g, x, y, w, h)`, `panel(…, alpha)` | Le panneau à biseau, étiré en 9 morceaux. |
| `slot(g, x, y, roleColor)` | Une case de 18 × 18, son contour coloré selon son rôle. |
| `field(g, x, y, w, h)` | Le creux d'un champ ou d'une jauge. |
| `button(g, x, y, w, h, active, hovered)` | Un bouton. |
| `band(g, x, y, w, h)` | Le bandeau d'un groupe dans une liste. |
| `title(g, font, title, x, y, width)` | Le titre, coupé d'un « … » s'il dépasse. |
| `verticalBar(…, long value, long max, top, bottom)` | Une jauge verticale, remplie depuis le bas d'un dégradé. |
| `verticalBar(…, float fraction, top, bottom)` | La même, lissée : le pixel du bord est à moitié transparent selon sa part. |
| `arrow(g, x, y, progress, max)`, `arrow(g, x, y, float fraction)` | La flèche de progression 24 × 16, entière ou lissée. |
| `arrowDown(…)` | La flèche 16 × 16 vers le bas, entière ou lissée. |
| `flame(g, x, y, burn, max)` | La flamme 14 × 14 d'une combustion. |
| `fluid(g, fluid, x, y)` | Un liquide dans une case de 16 × 16. |
| `fluidGauge(g, x, y, w, h, fluid, amount, capacity)` | Une jauge de liquide : la texture du liquide, empilée depuis le bas. |
| `glow(g, x, y, w, h, rgb, strength)` | Un halo d'un pixel, à faire pulser. |
| `tierBand(g, x, y, w, h, tier)` | La bande du palier, aux couleurs du métal des modèles. Rien au palier de base. |
| `tierTitle(title, tier)` | « Broyeur (Élite) » ; le titre lui-même au palier de base. |
| `craftableCorner(g, x, y)` | Le coin violet d'une case fabricable. |
| `grouped(n)`, `shortCount(n)` | « 20 480 » en français, « 20,480 » ailleurs ; « 1.5k ». |
| `snapScale`, `fitScale`, `snapToPixel`, `ellipsize`, `firstLines` | Un texte réduit qui reste net, un texte qui tient dans sa place. |

Les couleurs : `BORDER`, `ACCENT` (cyan), `VIOLET`, `RED`, `SLOT`, `TEXT`, `TEXT_DIM`. Les textures sont celles de Piko
(`piko:textures/gui/panel.png`…).

## Les animations : `SmoothValue` et `PikoAnimations`

```java
public final class SmoothValue {
    public SmoothValue(float rate, boolean snapDown); // rate dans ]0, 1]
    public void tick(float target);  // 20 fois par seconde
    public void jump(float value);   // sans glisser
    public float get(float partialTick);
}

public final class PikoAnimations {
    public static float pulse(long gameTime, float partialTick, int periodTicks); // 0 -> 1 -> 0
    public static float ease(float t);                                           // smoothstep
    public static int lerpColor(int argbA, int argbB, float t);
    public static Fill fill(float fraction, int length);                         // pixels pleins + bord
}
```

- **`rate`** : la part de l'écart rattrapée à chaque tick. Avec 0,5, une jauge rattrape 97 % d'un saut en 5 ticks (un quart de
  seconde). Avec 1, la valeur n'est pas lissée, seulement interpolée entre deux ticks.
- **`snapDown`** : vrai pour une progression. Elle retombe à 0 en fin de cycle d'un coup, au lieu de redescendre en glissant.
- **Le premier tick** d'une `SmoothValue` neuve prend sa cible d'un coup ; `jump` fait de même à tout moment.
- **`pulse`** suit le temps du monde (`minecraft.level.getGameTime()`) : tous les écrans pulsent ensemble.

## Exemple complet

Le spectromètre d'un addon : deux onglets (l'analyse et les réglages), une jauge d'énergie lissée, une jauge de liquide, une
flèche au bord doux et un voyant qui pulse.

```java
// 1. Le menu (commun)
public class SpectrometerMenu extends PikoMenu {
    private final SpectrometerBlockEntity machine;

    public SpectrometerMenu(int id, Inventory inventory, SpectrometerBlockEntity machine) {
        this(id, inventory, machine, GuiValueData.server(machine));
    }

    private SpectrometerMenu(int id, Inventory inventory, SpectrometerBlockEntity machine, GuiValueData values) {
        super(MonAddonMenus.SPECTROMETER.get(), id, machine, values);
        this.machine = machine;
        addMachineSlot(machine.items(), SlotSpec.input(0, 44, 35).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.output(1, 116, 35).onPage(1));
        addMachineSlot(machine.items(), SlotSpec.input(2, 44, 35).onPage(2)); // le filtre, sur l'onglet des reglages
        addMachineSlot(machine.items(), SlotSpec.upgrade(3, PikoRegistries.UPGRADE_TYPES.getHolderOrThrow(
                ResourceKey.create(PikoRegistries.UPGRADE_TYPE_KEY, PikoApi.id("speed")))));
        addPlayerInventory(inventory, 0);
    }

    public static SpectrometerMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new SpectrometerMenu(id, inventory, PikoMenu.hostAt(inventory, buf, SpectrometerBlockEntity.class), GuiValueData.client());
    }

    public SpectrometerBlockEntity machine() {
        return machine;
    }
}

// 2. Son type de menu
public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, "monaddon");
public static final DeferredHolder<MenuType<?>, MenuType<SpectrometerMenu>> SPECTROMETER =
        MENUS.register("spectrometer", () -> IMenuTypeExtension.create(SpectrometerMenu::fromNetwork));

// 3. Le bloc-entite : MenuProvider (le PikoEntityBlock de l'API ouvre le menu) et source des valeurs d'ecran
public class SpectrometerBlockEntity extends PoweredBlockEntity implements MenuProvider, GuiValueSource {
    @Override
    public int guiValue(Holder<GuiValueType> value) {
        if (value.is(PikoGuiValueIds.ENERGY.getKey())) return getEnergy().getEnergyStored();
        if (value.is(PikoGuiValueIds.MAX_ENERGY.getKey())) return getEnergy().getMaxEnergyStored();
        if (value.is(PikoGuiValueIds.PROGRESS.getKey())) return progress;
        if (value.is(PikoGuiValueIds.MAX_PROGRESS.getKey())) return maxProgress;
        if (value.is(MonAddonGuiValues.COOLANT.getKey())) return coolant.getFluidAmount();
        return 0; // une valeur que cet ecran n'affiche pas
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new SpectrometerMenu(id, inventory, this);
    }
    // ...
}

// 4. L'ecran (client)
public class SpectrometerScreen extends PikoScreen<SpectrometerMenu> {
    private final SmoothValue energy;
    private final SmoothValue progress;

    public SpectrometerScreen(SpectrometerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, PikoGui.tierTitle(title, Tierable.tierOf(menu.machine().getBlockState()).orElse(MachineTier.BASE)));
        setTabs(List.of(new ScreenTab(Component.translatable("gui.monaddon.spectrometer.analysis"), new ItemStack(Items.SPYGLASS)),
                new ScreenTab(Component.translatable("gui.monaddon.spectrometer.settings"), new ItemStack(Items.COMPARATOR))));
        energy = smooth(PikoGuiValueIds.ENERGY, 0.5f, false);
        progress = smooth(PikoGuiValueIds.PROGRESS, 0.6f, true);
    }

    @Override
    protected void renderMachineBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        super.renderMachineBg(g, partialTick, mouseX, mouseY);
        energyBar(g, 8, 17, 12, 52, energy, partialTick);
        if (menu.page() == 1) {
            int max = menu.value(PikoGuiValueIds.MAX_PROGRESS);
            PikoGui.arrow(g, leftPos + 76, topPos + 35, max > 0 ? progress.get(partialTick) / max : 0);
            PikoGui.fluidGauge(g, leftPos + 140, topPos + 17, 16, 52, new FluidStack(Fluids.WATER, 1),
                    menu.value(MonAddonGuiValues.COOLANT), 8000);
            float glow = PikoAnimations.pulse(minecraft.level.getGameTime(), partialTick, 40);
            PikoGui.glow(g, leftPos + 115, topPos + 34, 18, 18, 0x3EC9D5, 0.3f + 0.7f * glow);
        }
        PikoGui.tierBand(g, leftPos + 4, topPos + imageHeight - 6, imageWidth - 8, 2,
                Tierable.tierOf(menu.machine().getBlockState()).orElse(MachineTier.BASE));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (!energyTooltip(g, 8, 17, 12, 52, mouseX, mouseY)) {
            renderTooltip(g, mouseX, mouseY);
        }
    }
}

// 5. L'enregistrement de l'ecran (bus du mod, client)
@SubscribeEvent
static void screens(RegisterMenuScreensEvent event) {
    event.register(MonAddonMenus.SPECTROMETER.get(), SpectrometerScreen::new);
}
```

## Pièges

- **Une progression lissée sans `snapDown`.** En fin de cycle, la progression retombe à 0 : sans `snapDown`, la flèche
  redescend en glissant à chaque recette.
- **Les cases avant l'inventaire.** `addMachineSlot` après `addPlayerInventory` lève une `IllegalStateException` : le Maj-clic
  compte sur les cases de la machine en premier.
- **Une valeur inconnue.** `guiValue` rend 0 pour toute valeur que la machine ne connaît pas, celles de Piko comprises.
- **Deux pages qui se recouvrent.** Les cases de pages différentes peuvent être au même endroit ; une case de page 0 et une case de
  page 1 ne le peuvent pas.
- **Les onglets et l'inventaire.** Les onglets se dessinent au-dessus du panneau : laissez au moins 20 pixels libres au-dessus de
  l'écran (c'est le cas d'un écran de 166 pixels de haut centré).
- **Le côté client.** `PikoScreen`, `PikoGui`, `SmoothValue`, `TierBands` et `ModuleColors` ne se chargent que chez le client. Le
  menu, les cases, `SlotSpec` et `GuiValueData` sont communs.
