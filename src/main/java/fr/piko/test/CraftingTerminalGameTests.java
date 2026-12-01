package fr.piko.test;

import static fr.piko.test.AutocraftGameTests.fakePlayer;
import static fr.piko.test.AutocraftGameTests.itemsOf;
import static fr.piko.test.AutocraftGameTests.live;
import static fr.piko.test.AutocraftGameTests.putDisksBack;
import static fr.piko.test.AutocraftGameTests.removeDisks;

import fr.piko.Piko;
import fr.piko.compat.mystical.MysticalCompat;
import fr.piko.network.CraftingTerminalFillPayload;
import fr.piko.recipe.WirelessUpgradeRecipe;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoMenus;
import fr.piko.storage.CraftingTerminalBlockEntity;
import fr.piko.storage.CraftingTerminalMenu;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.WirelessCraftingTerminalItem;
import fr.piko.storage.WirelessCraftingTerminalMenu;
import fr.piko.storage.WirelessTerminalItem;
import fr.piko.storage.craft.CraftRateLimiter;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.flag.FeatureFlagRegistry;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * Le terminal de fabrication : un bloc du reseau avec une grille 3 x 3 gardee, un resultat calcule a chaque changement et des cases qui ne
 * se chevauchent pas ; puis sa boucle de fabrication : un clic sur le resultat fait une fabrication au curseur, Maj + clic une pile,
 * le bouton « tout fabriquer » (Espace + clic) remplit l'inventaire, chaque case videe est reapprovisionnee par le reseau, les restes ne
 * se perdent jamais, et les deux boutons vident la grille. Enfin le remplissage du « + » de JEI : piles gardees, mises de cote, reseau puis
 * inventaire, jeux entiers avec Maj, gardes et bornes du paquet. Et le terminal de fabrication sans fil : sa grille rangee sur l'objet tenu,
 * qui ne tombe ni ne double, la case de l'objet verrouillee, hors de portee seul l'inventaire, la meme boucle, et la recette d'amelioration.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class CraftingTerminalGameTests {
    /** Sur le cable du reseau de {@link StorageGameTests#buildNetwork}. */
    static final BlockPos CRAFT_TERMINAL = new BlockPos(1, 2, 1);
    private static final BlockPos SECOND = new BlockPos(3, 2, 1);

    record Bench(CraftingTerminalBlockEntity terminal, ServerPlayer player, CraftingTerminalMenu menu, StorageNetwork network) {}

    /** Le reseau, le terminal de fabrication sur le cable, un joueur factice a 2 blocs et son menu (identifiant 7). */
    static Bench bench(GameTestHelper helper, String name) {
        return bench(helper, name, GameType.SURVIVAL);
    }

    /** Comme {@link #bench(GameTestHelper, String)}, avec ce mode de jeu pour le joueur factice. */
    static Bench bench(GameTestHelper helper, String name, GameType mode) {
        StorageGameTests.buildNetwork(helper);
        helper.setBlock(CRAFT_TERMINAL, PikoBlocks.CRAFTING_TERMINAL.get());
        // le reseau se relit apres la pose : le terminal en est un membre
        StorageNetwork network = StorageNetworkManager.find(helper.getLevel(), helper.absolutePos(CRAFT_TERMINAL));
        CraftingTerminalBlockEntity terminal = helper.getBlockEntity(CRAFT_TERMINAL);
        ServerPlayer player = fakePlayer(helper, name, mode);
        Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        player.moveTo(near.x, near.y, near.z);
        CraftingTerminalMenu menu = new CraftingTerminalMenu(7, player.getInventory(), helper.absolutePos(CRAFT_TERMINAL));
        player.containerMenu = menu;
        return new Bench(terminal, player, menu, network);
    }

    /** Remplit la grille du bloc, puis laisse le menu voir le changement. */
    static void grid(Bench b, Map<Integer, ItemStack> cells) {
        for (Map.Entry<Integer, ItemStack> cell : cells.entrySet()) {
            b.terminal().grid().setStackInSlot(cell.getKey(), cell.getValue());
        }
        b.menu().broadcastChanges();
    }

    private static int onTheGround(GameTestHelper helper, Item item) {
        return itemsOf(helper, item).stream().mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    /** Le terminal de fabrication est un bloc du reseau : il touche le cable, voit l'ordinateur central, et son menu voit le reseau en ligne. */
    @GameTest(template = "empty5")
    public static void craftingTerminalIsOnTheNetwork(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_reseau");
        BlockPos terminal = helper.absolutePos(CRAFT_TERMINAL);
        var graph = StorageNetworkManager.graph(helper.getLevel(), terminal);
        helper.assertTrue(graph.members().contains(terminal), "le terminal de fabrication est un membre du reseau");
        helper.assertTrue(graph.controller() != null && graph.controller().equals(helper.absolutePos(StorageGameTests.CONTROLLER)),
                "il voit l'ordinateur central : " + graph.controller());
        helper.succeedWhen(() -> helper.assertTrue(b.menu().contents().online(), "le menu voit le reseau en ligne"));
    }

    /** La case resultat montre ce que la grille fabrique, et suit une grille changee par un autre menu ouvert sur le meme bloc. */
    @GameTest(template = "empty5")
    public static void craftingTerminalShowsResult(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_resultat");
        helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().isEmpty(), "une grille vide ne fabrique rien");
        grid(b, Map.of(0, new ItemStack(Items.OAK_PLANKS), 3, new ItemStack(Items.OAK_PLANKS)));
        ItemStack result = b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem();
        helper.assertTrue(result.is(Items.STICK) && result.getCount() == 4, "deux planches l'une sur l'autre : 4 batons : " + result);
        // la grille du bloc ne bouge pas : l'apercu ne consomme rien
        helper.assertTrue(b.terminal().grid().getStackInSlot(0).getCount() == 1 && b.terminal().grid().getStackInSlot(3).getCount() == 1,
                "l'apercu ne prend rien a la grille");

        // un second joueur, un second menu sur le meme bloc : il vide une case, le premier menu suit au broadcastChanges suivant
        ServerPlayer other = fakePlayer(helper, "piko_fab_resultat_bis", GameType.SURVIVAL);
        CraftingTerminalMenu second = new CraftingTerminalMenu(8, other.getInventory(), helper.absolutePos(CRAFT_TERMINAL));
        second.getSlot(CraftingTerminalMenu.GRID_FIRST + 3).set(ItemStack.EMPTY);
        b.menu().broadcastChanges();
        helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().is(Items.OAK_BUTTON),
                "une planche seule : un bouton : " + b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem());
        second.getSlot(CraftingTerminalMenu.GRID_FIRST).set(ItemStack.EMPTY);
        b.menu().broadcastChanges();
        helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().isEmpty(), "la grille est vide : plus de resultat");
        helper.succeed();
    }

    /** La grille s'ecrit en NBT et se relit identique (cases vides comprises) ; un tag abime donne une grille vide, sans exception. */
    @GameTest(template = "empty5")
    public static void craftingTerminalGridIsSaved(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_sauvegarde");
        b.terminal().grid().setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 3));
        b.terminal().grid().setStackInSlot(8, new ItemStack(Items.BUCKET));
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = b.terminal().saveWithoutMetadata(registries);

        helper.setBlock(SECOND, PikoBlocks.CRAFTING_TERMINAL.get());
        CraftingTerminalBlockEntity second = helper.getBlockEntity(SECOND);
        second.loadWithComponents(tag, registries);
        for (int i = 0; i < CraftingTerminalBlockEntity.SLOTS; i++) {
            helper.assertTrue(ItemStack.matches(b.terminal().grid().getStackInSlot(i), second.grid().getStackInSlot(i)),
                    "meme case " + i + " : " + second.grid().getStackInSlot(i));
        }
        helper.assertTrue(second.grid().getStackInSlot(0).getCount() == 3 && second.grid().getStackInSlot(8).is(Items.BUCKET), "3 planches et un seau");

        // un tag dont toutes les piles sont inconnues (objets d'un mod disparu) : la lecture les signale au journal, c'est attendu ici
        CompoundTag damaged = tag.copy();
        ListTag list = new ListTag();
        for (int i = 0; i < CraftingTerminalBlockEntity.SLOTS; i++) {
            CompoundTag unknown = new CompoundTag();
            unknown.putString("id", "piko:objet_qui_n_existe_pas");
            unknown.putInt("count", 1);
            list.add(unknown);
        }
        damaged.put("grid", list);
        helper.setBlock(new BlockPos(3, 2, 3), PikoBlocks.CRAFTING_TERMINAL.get());
        CraftingTerminalBlockEntity reloaded = helper.getBlockEntity(new BlockPos(3, 2, 3));
        reloaded.loadWithComponents(damaged, registries);
        for (int i = 0; i < CraftingTerminalBlockEntity.SLOTS; i++) {
            helper.assertTrue(reloaded.grid().getStackInSlot(i).isEmpty(), "la grille abimee est vide : case " + i);
        }
        helper.succeed();
    }

    /**
     * Une pile illisible laisse sa case vide et ne decale rien : dans une grille de fabrication la place est la recette. Des planches en 0, un
     * objet inconnu en 1 et des planches en 4 reviennent en 0 (planches), 1 (vide) et 4 (planches), et non en 0 et 3, qui feraient des batons ;
     * l'apercu est vide. Un tag ecrit a la main avec plus de neuf piles : les neuf premieres restent a leur place, les autres sont ecartees.
     */
    @GameTest(template = "empty5")
    public static void craftingTerminalKeepsTheCellsOfAnUnreadableStack(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_illisible");
        b.terminal().grid().setStackInSlot(0, new ItemStack(Items.OAK_PLANKS));
        b.terminal().grid().setStackInSlot(4, new ItemStack(Items.OAK_PLANKS));
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = b.terminal().saveWithoutMetadata(registries);
        CompoundTag unknown = new CompoundTag();
        unknown.putString("id", "piko:objet_qui_n_existe_pas");
        unknown.putInt("count", 1);

        // une pile inconnue en case 1 : la lecture la signale au journal, c'est attendu ici
        CompoundTag mixed = tag.copy();
        mixed.getList("grid", Tag.TAG_COMPOUND).set(1, unknown);
        BlockPos secondPos = new BlockPos(3, 2, 3);
        helper.setBlock(secondPos, PikoBlocks.CRAFTING_TERMINAL.get());
        CraftingTerminalBlockEntity second = helper.getBlockEntity(secondPos);
        second.loadWithComponents(mixed, registries);
        helper.assertTrue(second.grid().getStackInSlot(0).is(Items.OAK_PLANKS), "les planches de la case 0 y sont : " + second.grid().getStackInSlot(0));
        helper.assertTrue(second.grid().getStackInSlot(1).isEmpty(), "la pile inconnue laisse la case 1 vide : " + second.grid().getStackInSlot(1));
        helper.assertTrue(second.grid().getStackInSlot(3).isEmpty(), "rien n'a glisse dans la case 3 : " + second.grid().getStackInSlot(3));
        helper.assertTrue(second.grid().getStackInSlot(4).is(Items.OAK_PLANKS), "les planches de la case 4 y sont : " + second.grid().getStackInSlot(4));
        ServerPlayer player = fakePlayer(helper, "piko_fab_illisible_bis", GameType.SURVIVAL);
        CraftingTerminalMenu menu = new CraftingTerminalMenu(9, player.getInventory(), helper.absolutePos(secondPos));
        helper.assertTrue(menu.getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().isEmpty(),
                "deux planches en diagonale ne font rien : " + menu.getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem());

        // dix piles : la dixieme, a la main, n'a pas de case
        CompoundTag tooLong = tag.copy();
        CompoundTag extra = new CompoundTag();
        extra.putString("id", "minecraft:oak_planks");
        extra.putInt("count", 5);
        tooLong.getList("grid", Tag.TAG_COMPOUND).add(extra);
        BlockPos thirdPos = new BlockPos(3, 2, 2);
        helper.setBlock(thirdPos, PikoBlocks.CRAFTING_TERMINAL.get());
        CraftingTerminalBlockEntity third = helper.getBlockEntity(thirdPos);
        third.loadWithComponents(tooLong, registries);
        for (int i = 0; i < CraftingTerminalBlockEntity.SLOTS; i++) {
            helper.assertTrue(ItemStack.matches(b.terminal().grid().getStackInSlot(i), third.grid().getStackInSlot(i)), "meme case " + i);
        }
        helper.succeed();
    }

    /** Casser le terminal fait tomber la grille, et rien deux fois : 3 planches, 1 seau, et le terminal de fabrication. */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void brokenCraftingTerminalDropsGrid(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_casse");
        grid(b, Map.of(0, new ItemStack(Items.OAK_PLANKS, 3), 4, new ItemStack(Items.BUCKET)));
        helper.getLevel().destroyBlock(helper.absolutePos(CRAFT_TERMINAL), true);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(onTheGround(helper, Items.OAK_PLANKS) == 3, "les 3 planches : " + onTheGround(helper, Items.OAK_PLANKS));
            helper.assertTrue(onTheGround(helper, Items.BUCKET) == 1, "le seau : " + onTheGround(helper, Items.BUCKET));
            helper.assertTrue(onTheGround(helper, PikoItems.CRAFTING_TERMINAL.get()) == 1, "le terminal de fabrication : "
                    + onTheGround(helper, PikoItems.CRAFTING_TERMINAL.get()));
            List<ItemEntity> all = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds());
            helper.assertTrue(all.size() == itemsOf(helper, Items.OAK_PLANKS).size() + itemsOf(helper, Items.BUCKET).size()
                    + itemsOf(helper, PikoItems.CRAFTING_TERMINAL.get()).size(), "rien d'autre ne tombe : " + all.size() + " objets");
            helper.succeed();
        });
    }

    /**
     * Aucune paire de cases du menu (16 x 16) ne se chevauche, aucune case n'est dans la grille du reseau (8, 18, 162 x 72) ni dans la bande
     * de la jauge de remplissage (8, 91, 162 x 2), et la derniere case du joueur tient dans l'ecran (242 px).
     */
    @GameTest(template = "empty5")
    public static void craftingTerminalSlotsDoNotOverlap(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_cases");
        List<Slot> slots = new ArrayList<>(b.menu().slots);
        helper.assertTrue(slots.size() == 46, "36 cases du joueur, 9 de grille, 1 de resultat : " + slots.size());
        for (int i = 0; i < slots.size(); i++) {
            Slot a = slots.get(i);
            helper.assertFalse(overlaps(a.x, a.y, 16, 16, 8, 18, 162, 72), "la case " + i + " est dans la grille du reseau");
            helper.assertFalse(overlaps(a.x, a.y, 16, 16, 8, 91, 162, 2), "la case " + i + " est dans la bande de la jauge");
            for (int j = i + 1; j < slots.size(); j++) {
                Slot c = slots.get(j);
                helper.assertFalse(overlaps(a.x, a.y, 16, 16, c.x, c.y, 16, 16), "les cases " + i + " et " + j + " se chevauchent");
            }
        }
        helper.assertTrue(slots.get(CraftingTerminalMenu.GRID_FIRST).x == 26 && slots.get(CraftingTerminalMenu.GRID_FIRST).y == 95, "la grille est en (26, 95)");
        helper.assertTrue(slots.get(CraftingTerminalMenu.RESULT_SLOT).x == 116 && slots.get(CraftingTerminalMenu.RESULT_SLOT).y == 113, "le resultat est en (116, 113)");
        helper.assertTrue(b.menu().inventoryY() + 82 == 242, "l'ecran fait 242 px de haut");
        helper.succeed();
    }

    /** La case resultat ne se prend ni ne se remplit par les chemins du vanilla : le menu la refuse aux deux sens (elle ne se prend que par la boucle). */
    @GameTest(template = "empty5")
    public static void craftingTerminalResultSlotIsInert(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_inerte");
        grid(b, Map.of(0, new ItemStack(Items.OAK_PLANKS), 3, new ItemStack(Items.OAK_PLANKS)));
        Slot result = b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT);
        helper.assertFalse(result.mayPickup(b.player()), "le resultat ne se prend pas");
        helper.assertFalse(result.mayPlace(new ItemStack(Items.STICK)), "le resultat ne se remplit pas");
        helper.assertTrue(b.menu().quickMoveStack(b.player(), CraftingTerminalMenu.RESULT_SLOT).isEmpty(), "Maj + clic sur le resultat ne fait rien");
        helper.assertTrue(result.getItem().is(Items.STICK), "le resultat est toujours la");
        helper.assertTrue(b.terminal().grid().getStackInSlot(0).getCount() == 1, "la grille est intacte");
        helper.succeed();
    }

    /**
     * Maj + clic : une case de la grille part dans l'inventaire, puis au reseau ; une case de l'inventaire part au reseau (comme le terminal).
     * Rien ne se perd : avec un inventaire plein, le reste va au reseau.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void craftingTerminalQuickMove(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_majclic");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(b.network().isActive(), "reseau")).thenExecute(() -> {
            grid(b, Map.of(0, new ItemStack(Items.OAK_PLANKS, 5), 1, new ItemStack(Items.STONE, 3)));
            b.menu().quickMoveStack(b.player(), CraftingTerminalMenu.GRID_FIRST);
            helper.assertTrue(b.terminal().grid().getStackInSlot(0).isEmpty(), "la case de la grille est vide");
            helper.assertTrue(countIn(b.player().getInventory(), Items.OAK_PLANKS) == 5, "les planches sont dans l'inventaire");

            // inventaire plein (de la terre dans toutes les cases libres) : la pierre de la grille ne rentre nulle part, elle va au reseau
            for (int i = 0; i < b.player().getInventory().items.size(); i++) {
                if (b.player().getInventory().items.get(i).isEmpty()) {
                    b.player().getInventory().items.set(i, new ItemStack(Items.DIRT, 64));
                }
            }
            b.menu().quickMoveStack(b.player(), CraftingTerminalMenu.GRID_FIRST + 1);
            helper.assertTrue(b.terminal().grid().getStackInSlot(1).isEmpty(), "la case de la grille est vide");
            helper.assertTrue(StorageGameTests.stock(b.network(), Items.STONE) == 3, "la pierre est au reseau : " + StorageGameTests.stock(b.network(), Items.STONE));

            // une case de l'inventaire part au reseau
            int dirtBefore = countIn(b.player().getInventory(), Items.DIRT);
            b.menu().quickMoveStack(b.player(), 1); // la case 0 porte les planches rangees plus haut
            helper.assertTrue(StorageGameTests.stock(b.network(), Items.DIRT) > 0 && countIn(b.player().getInventory(), Items.DIRT) < dirtBefore,
                    "la terre part au reseau");
        }).thenSucceed();
    }

    // --- la boucle de fabrication ---

    /** Les planches de la recette des batons (deux planches l'une sur l'autre), a neuf. */
    private static Map<Integer, ItemStack> stickGrid() {
        return Map.of(0, new ItemStack(Items.OAK_PLANKS), 3, new ItemStack(Items.OAK_PLANKS));
    }

    /** La suite ne s'execute qu'une fois le reseau en ligne. */
    private static GameTestSequence online(GameTestHelper helper, Bench b) {
        return helper.startSequence().thenWaitUntil(() -> helper.assertTrue(b.network().isActive(), "reseau en ligne"));
    }

    private static void click(Bench b, int slot, int button, ClickType type) {
        b.menu().clicked(slot, button, type, b.player());
    }

    private static long stock(GameTestHelper helper, Item item) {
        return StorageGameTests.stock(live(helper), item);
    }

    /** Une pile de la grille du bloc. */
    private static ItemStack cell(Bench b, int index) {
        return b.terminal().grid().getStackInSlot(index);
    }

    private static void assertGridEmpty(GameTestHelper helper, Bench b) {
        for (int i = 0; i < CraftingTerminalBlockEntity.SLOTS; i++) {
            helper.assertTrue(cell(b, i).isEmpty(), "la grille est vide : case " + i + " " + cell(b, i));
        }
    }

    /** Toutes les cases libres du joueur recoivent de la terre : l'inventaire est plein. */
    private static void fillInventory(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            if (player.getInventory().items.get(i).isEmpty()) {
                player.getInventory().items.set(i, new ItemStack(Items.DIRT, 64));
            }
        }
    }

    /** La spec : 10 planches au reseau, deux planches dans la grille, « tout fabriquer » : 24 batons dans l'inventaire, plus rien au reseau. */
    @GameTest(template = "empty5")
    public static void craftingTerminalDrawsFromNetwork(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_puise");
        online(helper, b).thenExecute(() -> {
            helper.assertTrue(live(helper).insert(new ItemStack(Items.OAK_PLANKS, 10), false).isEmpty(), "10 planches au reseau");
            grid(b, stickGrid());
            helper.assertTrue(b.menu().clickMenuButton(b.player(), CraftingTerminalMenu.BUTTON_CRAFT_ALL), "le bouton est connu du menu");
            helper.assertTrue(countIn(b.player().getInventory(), Items.STICK) == 24, "24 batons dans l'inventaire : " + countIn(b.player().getInventory(), Items.STICK));
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 0, "plus de planche au reseau : " + stock(helper, Items.OAK_PLANKS));
            assertGridEmpty(helper, b);
            helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().isEmpty(), "l'apercu suit : la grille est vide");
            helper.assertTrue(b.menu().getCarried().isEmpty(), "le curseur n'est pas touche");
        }).thenSucceed();
    }

    /**
     * Un clic sur le resultat fait une fabrication au curseur (le clic droit fait de meme) : 4 batons, puis 8, et le reseau rend deux planches
     * a chaque fois. Avec 62 batons au curseur, la place manque pour 4 de plus : rien n'est fabrique, ni pris a la grille ou au reseau.
     */
    @GameTest(template = "empty5")
    public static void clickCraftsOneToCursor(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_curseur");
        online(helper, b).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 10), false);
            grid(b, stickGrid());
            click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
            helper.assertTrue(b.menu().getCarried().is(Items.STICK) && b.menu().getCarried().getCount() == 4, "4 batons au curseur : " + b.menu().getCarried());
            click(b, CraftingTerminalMenu.RESULT_SLOT, 1, ClickType.PICKUP);
            helper.assertTrue(b.menu().getCarried().is(Items.STICK) && b.menu().getCarried().getCount() == 8, "le clic droit fait de meme : 8 batons : " + b.menu().getCarried());
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 6, "6 planches au reseau : " + stock(helper, Items.OAK_PLANKS));
            helper.assertTrue(cell(b, 0).getCount() == 1 && cell(b, 3).getCount() == 1, "la grille est reapprovisionnee");
            helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().is(Items.STICK), "l'apercu est toujours la");

            // 62 batons au curseur : 4 de plus font 66, la place manque
            b.menu().setCarried(new ItemStack(Items.STICK, 62));
            click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
            helper.assertTrue(b.menu().getCarried().getCount() == 62, "rien n'est fabrique : " + b.menu().getCarried());
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 6, "le reseau n'a rien rendu : " + stock(helper, Items.OAK_PLANKS));
            helper.assertTrue(cell(b, 0).getCount() == 1 && cell(b, 3).getCount() == 1, "la grille n'est pas touchee");

            // un autre objet au curseur : il ne se melange pas, rien n'est fabrique
            b.menu().setCarried(new ItemStack(Items.DIRT));
            click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
            helper.assertTrue(b.menu().getCarried().is(Items.DIRT) && stock(helper, Items.OAK_PLANKS) == 6, "un autre objet au curseur : rien n'est fabrique");
        }).thenSucceed();
    }

    /** Maj + clic : une pile de resultat dans l'inventaire (64 batons, soit 16 fabrications), pas davantage. */
    @GameTest(template = "empty5")
    public static void shiftClickCraftsOneStack(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_pile");
        online(helper, b).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 100), false);
            grid(b, stickGrid());
            click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE);
            helper.assertTrue(countIn(b.player().getInventory(), Items.STICK) == 64, "exactement 64 batons : " + countIn(b.player().getInventory(), Items.STICK));
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 68, "68 planches au reseau : " + stock(helper, Items.OAK_PLANKS));
            helper.assertTrue(cell(b, 0).getCount() == 1 && cell(b, 3).getCount() == 1 && cell(b, 1).isEmpty(), "la grille est toujours la meme recette");
            helper.assertTrue(b.menu().getCarried().isEmpty(), "le curseur n'est pas touche");
        }).thenSucceed();
    }

    /** Une case videe reprend un objet identique au reseau, une case qui garde des piles n'en reprend pas. */
    @GameTest(template = "empty5")
    public static void refillTakesOnePerEmptiedSlot(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_reappro");
        online(helper, b).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 10), false);
            grid(b, Map.of(0, new ItemStack(Items.OAK_PLANKS), 3, new ItemStack(Items.OAK_PLANKS, 5)));
            click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
            helper.assertTrue(cell(b, 0).is(Items.OAK_PLANKS) && cell(b, 0).getCount() == 1, "la case videe reprend 1 planche : " + cell(b, 0));
            helper.assertTrue(cell(b, 3).getCount() == 4, "l'autre case garde ses piles, sans reapprovisionnement : " + cell(b, 3));
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 9, "une seule planche prise au reseau : " + stock(helper, Items.OAK_PLANKS));
            helper.assertTrue(b.menu().getCarried().is(Items.STICK) && b.menu().getCarried().getCount() == 4, "4 batons au curseur");
        }).thenSucceed();
    }

    /**
     * La boucle s'arrete quand le resultat change : 2 + 2 + 1 + 1 planches font un etabli, puis il reste deux planches cote a cote, une plaque
     * de pression : un autre resultat, qui n'est pas fabrique (« tout fabriquer » s'arrete) mais s'affiche en apercu.
     */
    @GameTest(template = "empty5")
    public static void craftLoopStopsWhenResultChanges(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_change");
        online(helper, b).thenExecute(() -> {
            grid(b, Map.of(0, new ItemStack(Items.OAK_PLANKS, 2), 1, new ItemStack(Items.OAK_PLANKS, 2), 3, new ItemStack(Items.OAK_PLANKS),
                    4, new ItemStack(Items.OAK_PLANKS)));
            helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().is(Items.CRAFTING_TABLE), "2 x 2 planches : un etabli en apercu");
            helper.assertTrue(b.menu().clickMenuButton(b.player(), CraftingTerminalMenu.BUTTON_CRAFT_ALL), "le bouton est connu");
            helper.assertTrue(countIn(b.player().getInventory(), Items.CRAFTING_TABLE) == 1, "un etabli dans l'inventaire : " + countIn(b.player().getInventory(), Items.CRAFTING_TABLE));
            helper.assertTrue(countIn(b.player().getInventory(), Items.OAK_PRESSURE_PLATE) == 0, "pas de plaque de pression : le resultat a change");
            helper.assertTrue(cell(b, 0).getCount() == 1 && cell(b, 1).getCount() == 1 && cell(b, 3).isEmpty() && cell(b, 4).isEmpty(),
                    "reste deux planches cote a cote : " + cell(b, 0) + " " + cell(b, 1) + " " + cell(b, 3) + " " + cell(b, 4));
            helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().is(Items.OAK_PRESSURE_PLATE), "la plaque de pression est en apercu : "
                    + b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem());
        }).thenSucceed();
    }

    /**
     * Le terminal fabrique ce que les motifs, le processeur et l'assembleur fabriquent deja : une recette d'ingenierie, trouvee par la meme
     * recherche que l'apercu. La recette du terminal de fabrication (PCP / ATA / PDP) : le curseur porte exactement l'objet de l'apercu.
     */
    @GameTest(template = "empty5")
    public static void engineeringGridCraftsInTerminal(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_ingenierie");
        online(helper, b).thenExecute(() -> {
            ItemStack plate = new ItemStack(PikoItems.STEEL_PLATE.get());
            ItemStack circuit = new ItemStack(PikoItems.ADVANCED_CIRCUIT.get());
            grid(b, Map.of(0, plate.copy(), 1, new ItemStack(PikoItems.ENGINEERING_TABLE.get()), 2, plate.copy(),
                    3, circuit.copy(), 4, new ItemStack(PikoItems.TERMINAL.get()), 5, circuit.copy(),
                    6, plate.copy(), 7, new ItemStack(PikoItems.DATA_CABLE.get()), 8, plate.copy()));
            ItemStack preview = b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().copy();
            helper.assertTrue(preview.is(PikoItems.CRAFTING_TERMINAL.get()), "l'apercu est un terminal de fabrication : " + preview);
            click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
            helper.assertTrue(ItemStack.matches(b.menu().getCarried(), preview), "le curseur porte exactement l'objet de l'apercu : " + b.menu().getCarried());
            assertGridEmpty(helper, b);
        }).thenSucceed();
    }

    /**
     * Les restes ne se perdent jamais : trois bouteilles de miel, trois clics au curseur (du sucre). La fiole vide va dans l'inventaire quand il
     * a de la place, au reseau quand l'inventaire est plein, et tombe aux pieds du joueur quand le reseau n'a plus de place non plus. Au total
     * : 9 sucres au curseur, 3 fioles retrouvees.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void remaindersNeverLost(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_restes");
        List<ItemStack> disks = new ArrayList<>();
        online(helper, b).thenExecute(() -> {
            grid(b, Map.of(0, new ItemStack(Items.HONEY_BOTTLE, 3)));
            // 1) inventaire libre : la fiole vide va dans l'inventaire
            click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
            helper.assertTrue(b.menu().getCarried().is(Items.SUGAR) && b.menu().getCarried().getCount() == 3, "3 sucres au curseur : " + b.menu().getCarried());
            helper.assertTrue(countIn(b.player().getInventory(), Items.GLASS_BOTTLE) == 1, "la fiole est dans l'inventaire : " + countIn(b.player().getInventory(), Items.GLASS_BOTTLE));
            // la fiole est mise de cote (comptee), et l'inventaire se remplit de terre : plus aucune place, pas meme pour une fiole de plus
            b.player().getInventory().items.replaceAll(stack -> stack.is(Items.GLASS_BOTTLE) ? ItemStack.EMPTY : stack);
            fillInventory(b.player());
            // 2) inventaire plein : la fiole va au reseau
            click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
            helper.assertTrue(stock(helper, Items.GLASS_BOTTLE) == 1, "la fiole est au reseau : " + stock(helper, Items.GLASS_BOTTLE));
            helper.assertTrue(countIn(b.player().getInventory(), Items.GLASS_BOTTLE) == 0, "pas de fiole dans l'inventaire plein");
            helper.assertTrue(onTheGround(helper, Items.GLASS_BOTTLE) == 0, "rien au sol");
            // 3) inventaire plein et reseau sans disque : la fiole tombe aux pieds du joueur
            disks.addAll(removeDisks(helper));
            click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
            helper.assertTrue(onTheGround(helper, Items.GLASS_BOTTLE) == 1, "la fiole est au sol : " + onTheGround(helper, Items.GLASS_BOTTLE));
            putDisksBack(helper, disks);
            // le bilan : 9 sucres, 3 fioles (une mise de cote, une au reseau, une au sol), la grille videe
            helper.assertTrue(b.menu().getCarried().is(Items.SUGAR) && b.menu().getCarried().getCount() == 9, "9 sucres au curseur : " + b.menu().getCarried());
            helper.assertTrue(stock(helper, Items.GLASS_BOTTLE) == 1, "la fiole du reseau est toujours la");
            assertGridEmpty(helper, b);
            List<ItemEntity> all = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds());
            helper.assertTrue(all.size() == 1, "une seule entite objet : " + all.size());
        }).thenSucceed();
    }

    /**
     * Une recette d'essai faite comme celle des essences de Mystical Agriculture : 4 pepites d'or autour d'un « cristal », un diamant en
     * resultat. Le cristal se rend lui-meme en reste, comme le {@code BaseReusableItem} de Cucumber : des cisailles reviennent abimees d'un
     * point (rien quand elles sont usees), comme le cristal d'infusion ; un totem d'immortalite ou une etoile du Nether (qui s'empile)
     * reviennent intacts, comme le cristal d'infusion maitre. A ajouter aux recettes le temps d'un tick, puis a retirer.
     */
    public static RecipeHolder<ShapedRecipe> crystalRecipe() {
        return new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(Piko.MOD_ID, "test_essence_au_cristal"),
                new ShapedRecipe("", CraftingBookCategory.MISC, ShapedRecipePattern.of(Map.of('N', Ingredient.of(Items.GOLD_NUGGET),
                        'C', Ingredient.of(Items.SHEARS, Items.TOTEM_OF_UNDYING, Items.NETHER_STAR)), List.of(" N ", "NCN", " N ")),
                        new ItemStack(Items.DIAMOND)) {
                    @Override
                    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
                        NonNullList<ItemStack> remaining = super.getRemainingItems(input);
                        for (int i = 0; i < input.size(); i++) {
                            ItemStack crystal = input.getItem(i);
                            if (crystal.is(Items.SHEARS) || crystal.is(Items.TOTEM_OF_UNDYING) || crystal.is(Items.NETHER_STAR)) {
                                remaining.set(i, crystalRemainder(crystal));
                            }
                        }
                        return remaining;
                    }
                });
    }

    /** Ce que rend un cristal : un exemplaire abime d'un point s'il s'abime (rien s'il est use), sinon un exemplaire intact. */
    public static ItemStack crystalRemainder(ItemStack crystal) {
        ItemStack rest = crystal.copyWithCount(1);
        if (!rest.isDamageableItem()) {
            return rest;
        }
        int damage = rest.getDamageValue() + 1;
        if (damage > rest.getMaxDamage()) {
            return ItemStack.EMPTY;
        }
        rest.setDamageValue(damage);
        return rest;
    }

    /** La grille de {@link #crystalRecipe} : le cristal au centre (case 4), {@code nuggets} pepites dans chacune des cases 1, 3, 5 et 7. */
    public static Map<Integer, ItemStack> crystalGrid(ItemStack crystal, int nuggets) {
        return Map.of(1, new ItemStack(Items.GOLD_NUGGET, nuggets), 3, new ItemStack(Items.GOLD_NUGGET, nuggets), 4, crystal,
                5, new ItemStack(Items.GOLD_NUGGET, nuggets), 7, new ItemStack(Items.GOLD_NUGGET, nuggets));
    }

    /**
     * Un reste de recette qui est l'objet meme de sa case (le cristal d'infusion, rendu abime d'un point par la recette des essences) reste dans
     * sa case, comme a l'etabli vanilla et dans le terminal d'AE2 : un clic le laisse dans la grille, et Maj + clic fabrique tout d'un coup.
     * Use, il disparait, sa case reste vide et la boucle s'arrete. Aucun cristal ne va a l'inventaire, au reseau ou par terre, aucun ne double.
     */
    @GameTest(template = "empty5")
    public static void crystalRemainderStaysInItsCell(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_cristal");
        RecipeManager recipes = helper.getLevel().getRecipeManager();
        List<RecipeHolder<?>> original = new ArrayList<>(recipes.getRecipes());
        online(helper, b).thenExecute(() -> {
            try {
                List<RecipeHolder<?>> both = new ArrayList<>(original);
                both.add(crystalRecipe());
                recipes.replaceRecipes(both);
                Inventory inventory = b.player().getInventory();
                grid(b, crystalGrid(new ItemStack(Items.SHEARS), 16));
                helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().is(Items.DIAMOND), "l'apercu est le diamant");

                // un clic : un diamant au curseur, le cristal abime d'un point reste dans sa case
                click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
                helper.assertTrue(b.menu().getCarried().is(Items.DIAMOND) && b.menu().getCarried().getCount() == 1, "1 diamant au curseur : " + b.menu().getCarried());
                helper.assertTrue(cell(b, 4).is(Items.SHEARS) && cell(b, 4).getDamageValue() == 1, "le cristal abime reste dans sa case : " + cell(b, 4));
                helper.assertTrue(countIn(inventory, Items.SHEARS) == 0, "pas de cristal dans l'inventaire : " + countIn(inventory, Items.SHEARS));

                // Maj + clic : les 15 jeux qui restent, d'un coup
                click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE);
                helper.assertTrue(countIn(inventory, Items.DIAMOND) == 15, "15 diamants de plus : " + countIn(inventory, Items.DIAMOND));
                helper.assertTrue(cell(b, 4).is(Items.SHEARS) && cell(b, 4).getDamageValue() == 16, "le cristal a servi 16 fois, dans sa case : " + cell(b, 4));
                for (int i : List.of(1, 3, 5, 7)) {
                    helper.assertTrue(cell(b, i).isEmpty(), "les pepites sont consommees : case " + i + " " + cell(b, i));
                }

                // un cristal a un usage de sa fin : deux fabrications, puis il est use ; sa case reste vide, la boucle s'arrete
                ItemStack worn = new ItemStack(Items.SHEARS);
                worn.setDamageValue(worn.getMaxDamage() - 1);
                grid(b, crystalGrid(worn, 16));
                click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE);
                helper.assertTrue(countIn(inventory, Items.DIAMOND) == 17, "2 diamants de plus : " + countIn(inventory, Items.DIAMOND));
                helper.assertTrue(cell(b, 4).isEmpty(), "le cristal use a disparu : " + cell(b, 4));
                helper.assertTrue(cell(b, 1).getCount() == 14, "deux jeux de pepites pris : " + cell(b, 1));

                helper.assertTrue(countIn(inventory, Items.SHEARS) == 0 && stock(helper, Items.SHEARS) == 0 && onTheGround(helper, Items.SHEARS) == 0,
                        "aucun cristal hors de la grille : inventaire " + countIn(inventory, Items.SHEARS) + ", reseau " + stock(helper, Items.SHEARS)
                                + ", sol " + onTheGround(helper, Items.SHEARS));
            } finally {
                recipes.replaceRecipes(original);
            }
        }).thenSucceed();
    }

    /**
     * Le cas signale par le joueur, avec les vrais objets de Mystical Agriculture (lance avec {@code -Ppiko.mystical=true} ; sans lui, le test
     * passe sans rien faire) : 4 piles de 16 essences d'inferium autour d'un cristal d'infusion. Maj + clic fait les 16 essences de prudentium
     * d'un coup, et le cristal reste dans sa case, abime de 16 usages. Puis de meme avec un cristal maitre, qui reste intact.
     */
    @GameTest(template = "empty5")
    public static void mysticalEssencesCraftAllWithTheCrystal(GameTestHelper helper) {
        if (!MysticalCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        Item inferium = MysticalCompat.item("inferium_essence");
        Item prudentium = MysticalCompat.item("prudentium_essence");
        Bench b = bench(helper, "piko_fab_cristal_ma");
        online(helper, b).thenExecute(() -> {
            Inventory inventory = b.player().getInventory();
            int done = 0;
            for (String name : List.of("infusion_crystal", "master_infusion_crystal")) {
                ItemStack crystal = new ItemStack(MysticalCompat.item(name));
                grid(b, Map.of(1, new ItemStack(inferium, 16), 3, new ItemStack(inferium, 16), 4, crystal.copy(), 5, new ItemStack(inferium, 16),
                        7, new ItemStack(inferium, 16)));
                helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().is(prudentium),
                        name + " : l'apercu est l'essence de prudentium : " + b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem());
                click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE);
                done += 16;
                helper.assertTrue(countIn(inventory, prudentium) == done, name + " : 16 essences d'un coup : " + countIn(inventory, prudentium));
                boolean worn = name.equals("infusion_crystal"); // le cristal maitre a des degats max a 0, mais revient toujours intact
                helper.assertTrue(cell(b, 4).is(crystal.getItem()) && (worn ? cell(b, 4).getDamageValue() == 16 : ItemStack.matches(cell(b, 4), crystal)),
                        name + " : le cristal reste dans sa case" + (worn ? ", abime de 16 usages" : ", intact") + " : " + cell(b, 4));
                helper.assertTrue(countIn(inventory, crystal.getItem()) == 0 && stock(helper, crystal.getItem()) == 0,
                        name + " : aucun cristal dans l'inventaire ni au reseau");
                b.terminal().grid().setStackInSlot(4, ItemStack.EMPTY);
            }
        }).thenSucceed();
    }

    /**
     * Les boutons de vidage : « vers le reseau » essaie le reseau, puis l'inventaire, puis le sol ; « vers l'inventaire » l'inverse.
     * Disques ouverts ou non, inventaire plein ou non, rien ne se perd.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void clearButtonsFallBack(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_vidage");
        List<ItemStack> disks = new ArrayList<>();
        online(helper, b).thenExecute(() -> {
            // vers le reseau, mais sans disque : les 5 planches vont dans l'inventaire
            grid(b, Map.of(0, new ItemStack(Items.OAK_PLANKS, 5), 4, new ItemStack(Items.STONE)));
            disks.addAll(removeDisks(helper));
            helper.assertTrue(b.menu().clickMenuButton(b.player(), CraftingTerminalMenu.BUTTON_CLEAR_TO_NETWORK), "le bouton est connu");
            helper.assertTrue(countIn(b.player().getInventory(), Items.OAK_PLANKS) == 5 && countIn(b.player().getInventory(), Items.STONE) == 1,
                    "les piles vont dans l'inventaire : " + countIn(b.player().getInventory(), Items.OAK_PLANKS) + " planches");
            assertGridEmpty(helper, b);
            helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().isEmpty(), "l'apercu suit la grille videe");

            // vers l'inventaire, mais l'inventaire est plein : les 5 planches vont au reseau
            b.player().getInventory().items.replaceAll(stack -> ItemStack.EMPTY);
            fillInventory(b.player());
            putDisksBack(helper, disks);
            grid(b, Map.of(0, new ItemStack(Items.OAK_PLANKS, 5)));
            helper.assertTrue(b.menu().clickMenuButton(b.player(), CraftingTerminalMenu.BUTTON_CLEAR_TO_INVENTORY), "le bouton est connu");
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 5, "les 5 planches sont au reseau : " + stock(helper, Items.OAK_PLANKS));
            helper.assertTrue(countIn(b.player().getInventory(), Items.OAK_PLANKS) == 0, "pas dans l'inventaire plein");
            assertGridEmpty(helper, b);

            // ni l'un ni l'autre (inventaire plein, plus de disque) : les planches tombent aux pieds du joueur
            disks.clear();
            disks.addAll(removeDisks(helper));
            grid(b, Map.of(0, new ItemStack(Items.OAK_PLANKS, 5)));
            b.menu().clickMenuButton(b.player(), CraftingTerminalMenu.BUTTON_CLEAR_TO_NETWORK);
            helper.assertTrue(onTheGround(helper, Items.OAK_PLANKS) == 5, "les planches sont au sol : " + onTheGround(helper, Items.OAK_PLANKS));
            assertGridEmpty(helper, b);
            putDisksBack(helper, disks);
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 5, "le reseau a toujours ses 5 planches");
        }).thenSucceed();
    }

    /**
     * Aucun ClickType forge sur la case resultat ne fabrique ni ne prend quoi que ce soit : ni SWAP, ni THROW, ni CLONE, ni PICKUP_ALL, ni
     * QUICK_CRAFT. La grille, le reseau, l'inventaire et le curseur restent tels quels, aucun objet ne tombe, et un identifiant de bouton
     * inconnu est refuse.
     */
    @GameTest(template = "empty5")
    public static void forgedClicksOnResultDoNothing(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_forge");
        online(helper, b).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 10), false);
            grid(b, stickGrid());
            b.player().getInventory().items.set(0, new ItemStack(Items.APPLE, 3));
            ItemStack dirt = new ItemStack(Items.DIRT, 5);
            List<ItemStack> inventory = new ArrayList<>(b.player().getInventory().items.stream().map(ItemStack::copy).toList());
            // le bouton de chaque clic : SWAP (case de l'inventaire 0, 1, 8 et main secondaire 40), THROW (sans puis avec Ctrl), CLONE, PICKUP_ALL, QUICK_CRAFT
            // plus des boutons que le vanilla n'envoie jamais pour PICKUP ni QUICK_MOVE (5, et 2 qui est celui du CLONE) : seuls 0 et 1 fabriquent
            int[] buttons = {0, 1, 8, 40, 0, 1, 2, 0, QUICK_CRAFT_START, QUICK_CRAFT_ADD, QUICK_CRAFT_END, 5, 5, 2};
            ClickType[] types = {ClickType.SWAP, ClickType.SWAP, ClickType.SWAP, ClickType.SWAP, ClickType.THROW, ClickType.THROW, ClickType.CLONE,
                    ClickType.PICKUP_ALL, ClickType.QUICK_CRAFT, ClickType.QUICK_CRAFT, ClickType.QUICK_CRAFT, ClickType.PICKUP, ClickType.QUICK_MOVE,
                    ClickType.PICKUP};
            for (int i = 0; i < types.length; i++) {
                // un PICKUP va au curseur : charge de terre, rien ne pourrait s'y ajouter et la garde des boutons ne serait pas eprouvee. Les PICKUP
                // aux boutons 5 et 2 (derniers de la liste) se jouent donc curseur vide : si la garde sautait, des batons y arriveraient
                ItemStack cursor = types[i] == ClickType.PICKUP && (buttons[i] == 5 || buttons[i] == 2) ? ItemStack.EMPTY : dirt.copy();
                b.menu().setCarried(cursor.copy());
                click(b, CraftingTerminalMenu.RESULT_SLOT, buttons[i], types[i]);
                helper.assertTrue(cell(b, 0).getCount() == 1 && cell(b, 3).getCount() == 1 && cell(b, 1).isEmpty(), types[i] + " : la grille n'a pas bouge");
                helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 10, types[i] + " : le reseau n'a pas bouge : " + stock(helper, Items.OAK_PLANKS));
                helper.assertTrue(ItemStack.matches(cursor, b.menu().getCarried()), types[i] + " bouton " + buttons[i] + " : le curseur n'a pas bouge : " + b.menu().getCarried());
                for (int slot = 0; slot < inventory.size(); slot++) {
                    helper.assertTrue(ItemStack.matches(inventory.get(slot), b.player().getInventory().items.get(slot)), types[i] + " : l'inventaire n'a pas bouge, case " + slot);
                }
                helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds()).isEmpty(), types[i] + " : aucun objet ne tombe");
            }
            helper.assertFalse(b.menu().clickMenuButton(b.player(), 99), "un identifiant inconnu est refuse");
            helper.assertFalse(b.menu().clickMenuButton(b.player(), -1), "un identifiant negatif aussi");
            helper.assertFalse(b.menu().clickMenuButton(b.player(), 3), "le premier identifiant libre aussi");
            helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().is(Items.STICK), "l'apercu est toujours la");
        }).thenSucceed();
    }

    /**
     * L'apercu et la fabrication suivent la meme regle de « derniere recette » : une grille qui va a deux recettes montre, et fabrique, celle que
     * le bloc a gardee, pas la premiere de la liste. On ajoute pour un instant une seconde recette d'etabli pour les deux planches l'une sur
     * l'autre (un diamant) ; sans derniere recette, l'apercu est celui des batons (la premiere) ; le bloc ayant gardee la seconde, l'apercu
     * la montre, et le clic fabrique cet objet-la. Les recettes sont remises dans la meme foulee (le serveur n'a qu'un fil).
     */
    @GameTest(template = "empty5")
    public static void previewAndCraftFollowTheLastRecipe(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_derniere");
        RecipeManager recipes = helper.getLevel().getRecipeManager();
        List<RecipeHolder<?>> original = new ArrayList<>(recipes.getRecipes());
        RecipeHolder<ShapedRecipe> diamond = new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(Piko.MOD_ID, "test_deux_planches_en_diamant"),
                new ShapedRecipe("", CraftingBookCategory.MISC, ShapedRecipePattern.of(Map.of('P', Ingredient.of(Items.OAK_PLANKS)), List.of("P", "P")),
                        new ItemStack(Items.DIAMOND)));
        online(helper, b).thenExecute(() -> {
            try {
                List<RecipeHolder<?>> both = new ArrayList<>(original);
                both.add(diamond);
                recipes.replaceRecipes(both);
                grid(b, stickGrid());
                helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().is(Items.STICK),
                        "sans derniere recette, la premiere : des batons : " + b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem());
                // le bloc garde la recette du diamant (comme apres une fabrication) ; la grille change, l'apercu suit
                b.terminal().rememberRecipe(diamond);
                b.terminal().grid().setStackInSlot(0, new ItemStack(Items.OAK_PLANKS));
                b.menu().broadcastChanges();
                ItemStack preview = b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().copy();
                helper.assertTrue(preview.is(Items.DIAMOND), "avec la derniere recette, l'apercu est le diamant : " + preview);
                click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
                helper.assertTrue(ItemStack.matches(b.menu().getCarried(), preview), "le clic fabrique ce que l'apercu montrait : " + b.menu().getCarried());
                helper.assertTrue(b.terminal().lastRecipe() == diamond, "le bloc garde cette recette");
            } finally {
                recipes.replaceRecipes(original);
            }
            // les recettes remises, le gestionnaire ne connait plus la recette du diamant : le bloc l'oublie, et l'apercu redonne des batons
            grid(b, stickGrid());
            helper.assertTrue(b.terminal().lastRecipe() == null, "une recette que le gestionnaire ne connait plus est oubliee");
            helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().is(Items.STICK), "les recettes sont remises : des batons");
        }).thenSucceed();
    }

    /**
     * Comme l'etabli vanilla, un resultat que les fonctionnalites activees du monde n'autorisent pas ne se montre pas et ne se fabrique pas
     * (l'apercu et la boucle). Le serveur de test les active toutes : pour la duree de la verification, les batons exigent une fonctionnalite
     * d'un autre univers, qu'aucun monde n'active (le champ est remis dans un finally, dans le meme tick).
     */
    @GameTest(template = "empty5")
    public static void resultOfADisabledFeatureIsNeitherShownNorCrafted(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_fonction");
        online(helper, b).thenExecute(() -> {
            FeatureFlagRegistry.Builder universe = new FeatureFlagRegistry.Builder("piko_test");
            universe.create(ResourceLocation.fromNamespaceAndPath(Piko.MOD_ID, "jamais_active"));
            FeatureFlagSet never = universe.build().allFlags();
            FeatureFlagSet vanilla = Items.STICK.requiredFeatures();
            Field required;
            try {
                required = Item.class.getDeclaredField("requiredFeatures");
                required.setAccessible(true);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("le champ des fonctionnalites requises d'un objet a change de nom", e);
            }
            try {
                live(helper).insert(new ItemStack(Items.OAK_PLANKS, 10), false);
                helper.assertTrue(new ItemStack(Items.STICK).isItemEnabled(helper.getLevel().enabledFeatures()), "les batons sont actives, d'abord");
                required.set(Items.STICK, never);
                helper.assertFalse(new ItemStack(Items.STICK).isItemEnabled(helper.getLevel().enabledFeatures()), "puis plus du tout");
                grid(b, stickGrid());
                helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().isEmpty(),
                        "l'apercu ne montre pas un objet d'une fonction desactivee : " + b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem());
                click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
                helper.assertTrue(b.menu().getCarried().isEmpty(), "rien n'est fabrique au clic : " + b.menu().getCarried());
                b.menu().clickMenuButton(b.player(), CraftingTerminalMenu.BUTTON_CRAFT_ALL);
                helper.assertTrue(countIn(b.player().getInventory(), Items.STICK) == 0, "ni par « tout fabriquer »");
                helper.assertTrue(cell(b, 0).getCount() == 1 && cell(b, 3).getCount() == 1 && stock(helper, Items.OAK_PLANKS) == 10,
                        "la grille et le reseau n'ont pas bouge");
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            } finally {
                try {
                    required.set(Items.STICK, vanilla);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
            // la fonctionnalite revenue, l'apercu aussi (au prochain changement de grille)
            grid(b, Map.of(0, new ItemStack(Items.OAK_PLANKS, 1), 3, new ItemStack(Items.OAK_PLANKS, 2)));
            helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().is(Items.STICK), "les batons sont de nouveau actives : l'apercu revient");
        }).thenSucceed();
    }

    /** Un menu qui compte ses diffusions : ce que le serveur fait a chaque tick, et que la boucle de fabrication ne doit pas declencher. */
    private static final class CountingMenu extends CraftingTerminalMenu {
        int broadcasts;

        CountingMenu(int containerId, Inventory inventory, BlockPos pos) {
            super(containerId, inventory, pos);
        }

        @Override
        public void broadcastChanges() {
            broadcasts++;
            super.broadcastChanges();
        }
    }

    /**
     * La boucle ne diffuse jamais le menu du joueur : tester la place de l'inventaire (des batons s'empilent sur ceux deja la) ne fait pas
     * avancer l'envoi du reseau du terminal, ni ne diffuse un etat intermediaire. « Tout fabriquer » (51 tours) puis Maj + clic (16 tours) :
     * zero diffusion ; la diffusion est celle du paquet de clic du serveur, une fois le clic fini.
     */
    @GameTest(template = "empty5")
    public static void craftLoopDoesNotBroadcastTheMenu(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_diffusion");
        CountingMenu counting = new CountingMenu(8, b.player().getInventory(), helper.absolutePos(CRAFT_TERMINAL));
        b.player().containerMenu = counting;
        online(helper, b).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 100), false);
            grid(b, stickGrid());
            counting.broadcasts = 0;
            helper.assertTrue(counting.clickMenuButton(b.player(), CraftingTerminalMenu.BUTTON_CRAFT_ALL), "le bouton est connu");
            helper.assertTrue(countIn(b.player().getInventory(), Items.STICK) == 204,
                    "102 planches : 51 fabrications, 204 batons : " + countIn(b.player().getInventory(), Items.STICK));
            helper.assertTrue(counting.broadcasts == 0, "« tout fabriquer » ne diffuse pas le menu : " + counting.broadcasts + " diffusions");
            // des batons sont deja dans l'inventaire : la place se calcule en les empilant
            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 100), false);
            grid(b, stickGrid());
            counting.broadcasts = 0;
            counting.clicked(CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE, b.player());
            helper.assertTrue(countIn(b.player().getInventory(), Items.STICK) == 268,
                    "une pile de plus : 268 batons : " + countIn(b.player().getInventory(), Items.STICK));
            helper.assertTrue(counting.broadcasts == 0, "Maj + clic ne diffuse pas le menu : " + counting.broadcasts + " diffusions");
        }).thenSucceed();
    }

    /**
     * Ce que fait la prise vanilla du resultat (ResultSlot.checkTakeAchievements) : apres un clic, la recette est dans le livre du joueur,
     * et l'evenement de fabrication de NeoForge part exactement une fois par fabrication, avec la grille d'avant. Un clic (4 batons), puis
     * « tout fabriquer » (5 fabrications de plus) : 6 evenements. Les statistiques ne se verifient pas ici : le joueur factice ignore
     * {@code awardStat}. L'ecouteur est retire dans un finally.
     */
    @GameTest(template = "empty5")
    public static void craftingTakesTheVanillaEffects(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_effets");
        RecipeHolder<?> stick = helper.getLevel().getRecipeManager().byKey(ResourceLocation.withDefaultNamespace("stick")).orElseThrow();
        List<ItemStack> crafted = new ArrayList<>();
        List<Boolean> matrixOk = new ArrayList<>();
        Consumer<PlayerEvent.ItemCraftedEvent> listener = event -> {
            if (event.getEntity() == b.player()) {
                crafted.add(event.getCrafting().copy());
                matrixOk.add(event.getInventory().getItem(0).is(Items.OAK_PLANKS) && event.getInventory().getItem(3).is(Items.OAK_PLANKS));
            }
        };
        online(helper, b).thenExecute(() -> {
            NeoForge.EVENT_BUS.addListener(PlayerEvent.ItemCraftedEvent.class, listener);
            try {
                live(helper).insert(new ItemStack(Items.OAK_PLANKS, 10), false);
                grid(b, stickGrid());
                helper.assertFalse(b.player().getRecipeBook().contains(stick), "le joueur ne connait pas encore la recette des batons");
                click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
                helper.assertTrue(crafted.size() == 1, "un clic, un evenement : " + crafted.size());
                helper.assertTrue(crafted.get(0).is(Items.STICK) && crafted.get(0).getCount() == 4, "l'evenement porte les 4 batons : " + crafted.get(0));
                helper.assertTrue(b.player().getRecipeBook().contains(stick), "la recette est debloquee");
                b.menu().clickMenuButton(b.player(), CraftingTerminalMenu.BUTTON_CRAFT_ALL);
                helper.assertTrue(crafted.size() == 6, "5 fabrications de plus, un evenement chacune : " + crafted.size());
                helper.assertFalse(matrixOk.contains(false), "chaque evenement voit la grille d'avant (des planches en 0 et 3) : " + matrixOk);
            } finally {
                NeoForge.EVENT_BUS.unregister(listener);
            }
        }).thenSucceed();
    }

    /**
     * La regle doLimitedCrafting, comme l'etabli vanilla : activee, une recette qui n'est pas speciale et que le joueur ne connait pas ne montre
     * rien et ne fabrique rien (ni au clic, ni par « tout fabriquer ») ; connue, elle s'affiche des le tick suivant et se fabrique. Une recette
     * d'ingenierie (speciale) se fabrique sans etre connue. La regle est remise dans un finally.
     */
    @GameTest(template = "empty5")
    public static void limitedCraftingRespectsTheRecipeBook(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_limite");
        RecipeHolder<?> stick = helper.getLevel().getRecipeManager().byKey(ResourceLocation.withDefaultNamespace("stick")).orElseThrow();
        GameRules.BooleanValue rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_LIMITED_CRAFTING);
        boolean before = rule.get();
        online(helper, b).thenExecute(() -> {
            try {
                rule.set(true, helper.getLevel().getServer());
                live(helper).insert(new ItemStack(Items.OAK_PLANKS, 10), false);
                grid(b, stickGrid());
                helper.assertFalse(b.player().getRecipeBook().contains(stick), "le joueur ne connait pas la recette des batons");
                helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().isEmpty(),
                        "recette inconnue : rien en apercu : " + b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem());
                // la recette cachee est retenue : tant que la grille ne change pas, on ne la cherche plus, on ne reteste que le droit du joueur
                int searches = b.menu().previewSearches();
                for (int tick = 0; tick < 5; tick++) {
                    b.menu().broadcastChanges();
                }
                helper.assertTrue(b.menu().previewSearches() == searches, "pas de nouvelle recherche en cinq ticks : " + searches + " puis " + b.menu().previewSearches());
                click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
                helper.assertTrue(b.menu().getCarried().isEmpty(), "rien n'est fabrique au clic : " + b.menu().getCarried());
                b.menu().clickMenuButton(b.player(), CraftingTerminalMenu.BUTTON_CRAFT_ALL);
                helper.assertTrue(countIn(b.player().getInventory(), Items.STICK) == 0, "ni par « tout fabriquer »");
                helper.assertTrue(cell(b, 0).getCount() == 1 && cell(b, 3).getCount() == 1 && stock(helper, Items.OAK_PLANKS) == 10,
                        "la grille et le reseau n'ont pas bouge");

                // la recette est obtenue : l'apercu apparait au prochain envoi, et le clic fabrique
                b.player().awardRecipes(List.of(stick));
                b.menu().broadcastChanges();
                helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().is(Items.STICK), "recette connue : les batons en apercu");
                click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
                helper.assertTrue(b.menu().getCarried().is(Items.STICK) && b.menu().getCarried().getCount() == 4, "4 batons au curseur : " + b.menu().getCarried());

                // une recette d'ingenierie est speciale : elle ne depend pas du livre de recettes
                b.menu().setCarried(ItemStack.EMPTY);
                ItemStack plate = new ItemStack(PikoItems.STEEL_PLATE.get());
                ItemStack circuit = new ItemStack(PikoItems.ADVANCED_CIRCUIT.get());
                for (int i = 0; i < CraftingTerminalBlockEntity.SLOTS; i++) {
                    b.terminal().grid().setStackInSlot(i, ItemStack.EMPTY);
                }
                grid(b, Map.of(0, plate.copy(), 1, new ItemStack(PikoItems.ENGINEERING_TABLE.get()), 2, plate.copy(),
                        3, circuit.copy(), 4, new ItemStack(PikoItems.TERMINAL.get()), 5, circuit.copy(),
                        6, plate.copy(), 7, new ItemStack(PikoItems.DATA_CABLE.get()), 8, plate.copy()));
                click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
                helper.assertTrue(b.menu().getCarried().is(PikoItems.CRAFTING_TERMINAL.get()), "la recette d'ingenierie se fabrique : " + b.menu().getCarried());
            } finally {
                rule.set(before, helper.getLevel().getServer());
            }
        }).thenSucceed();
    }

    /** Les boutons d'un clic QUICK_CRAFT forge : debut, ajout d'une case, fin (type 0 = repartition egale, bouton gauche). */
    private static final int QUICK_CRAFT_START = AbstractContainerMenu.getQuickcraftMask(0, 0);
    private static final int QUICK_CRAFT_ADD = AbstractContainerMenu.getQuickcraftMask(1, 0);
    private static final int QUICK_CRAFT_END = AbstractContainerMenu.getQuickcraftMask(2, 0);

    /** « Tout fabriquer » s'arrete quand l'inventaire est plein : une seule case libre, 64 batons, et la fabrication suivante ne consomme rien. */
    @GameTest(template = "empty5")
    public static void craftAllStopsWhenTheInventoryIsFull(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_plein");
        online(helper, b).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 1000), false);
            grid(b, stickGrid());
            fillInventory(b.player());
            b.player().getInventory().items.set(20, ItemStack.EMPTY); // une seule case libre : 64 batons au plus
            b.menu().clickMenuButton(b.player(), CraftingTerminalMenu.BUTTON_CRAFT_ALL);
            helper.assertTrue(countIn(b.player().getInventory(), Items.STICK) == 64, "64 batons : " + countIn(b.player().getInventory(), Items.STICK));
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 1000 - 32, "16 fabrications, 32 planches prises : " + stock(helper, Items.OAK_PLANKS));
            helper.assertTrue(cell(b, 0).getCount() == 1 && cell(b, 3).getCount() == 1, "la grille est prete pour la suite");
            helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().is(Items.STICK), "l'apercu est toujours la");
        }).thenSucceed();
    }

    /**
     * Reseau hors ligne : il ne reapprovisionne rien et ne recoit rien. Les 5 bouteilles de miel du reseau y restent, la case videe reste
     * vide, et la fiole vide, avec un inventaire plein, tombe au sol : elle n'est pas perdue.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void offlineNetworkRefillsAndReceivesNothing(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_hors_ligne");
        StorageControllerBlockEntity controller = helper.getBlockEntity(StorageGameTests.CONTROLLER);
        online(helper, b).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.HONEY_BOTTLE, 5), false);
            grid(b, Map.of(0, new ItemStack(Items.HONEY_BOTTLE)));
            fillInventory(b.player());
            controller.getEnergy().setStored(0);
        }).thenWaitUntil(() -> helper.assertFalse(live(helper).isActive(), "le reseau est hors ligne")).thenExecute(() -> {
            click(b, CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP);
            helper.assertTrue(b.menu().getCarried().is(Items.SUGAR) && b.menu().getCarried().getCount() == 3, "la grille fabrique quand meme : " + b.menu().getCarried());
            helper.assertTrue(cell(b, 0).isEmpty(), "la case videe n'est pas reapprovisionnee : " + cell(b, 0));
            helper.assertTrue(onTheGround(helper, Items.GLASS_BOTTLE) == 1, "la fiole tombe au sol : " + onTheGround(helper, Items.GLASS_BOTTLE));
            controller.getEnergy().setStored(StorageControllerBlockEntity.CAPACITY);
        }).thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "le reseau est revenu")).thenExecute(() -> {
            helper.assertTrue(stock(helper, Items.HONEY_BOTTLE) == 5, "le reseau a ses 5 bouteilles de miel : " + stock(helper, Items.HONEY_BOTTLE));
            helper.assertTrue(stock(helper, Items.GLASS_BOTTLE) == 0, "et aucune fiole : elle est au sol");
        }).thenSucceed();
    }

    /** Deux rectangles (x, y, largeur, hauteur) qui partagent au moins un pixel. */
    private static boolean overlaps(int x1, int y1, int w1, int h1, int x2, int y2, int w2, int h2) {
        return x1 < x2 + w2 && x2 < x1 + w1 && y1 < y2 + h2 && y2 < y1 + h1;
    }

    private static int countIn(net.minecraft.world.entity.player.Inventory inventory, Item item) {
        int total = 0;
        for (ItemStack stack : inventory.items) {
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /** Le menu ne reste valide que pres d'un terminal de fabrication : casse, ou trop loin, il se ferme. */
    @GameTest(template = "empty5")
    public static void craftingTerminalMenuStaysValidOnlyNearTheBlock(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_valide");
        helper.assertTrue(b.menu().stillValid(b.player()), "a 2 blocs, le menu est valide");
        Vec3 far = helper.absoluteVec(new Vec3(1.5, 1, 14.5));
        b.player().moveTo(far.x, far.y, far.z);
        helper.assertFalse(b.menu().stillValid(b.player()), "a plus de 8 blocs, il ne l'est plus");
        Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        b.player().moveTo(near.x, near.y, near.z);
        helper.assertTrue(b.menu().stillValid(b.player()), "revenu, il l'est de nouveau");
        // un bloc sans entite (le terminal ordinaire) n'est pas un terminal de fabrication
        helper.setBlock(CRAFT_TERMINAL, PikoBlocks.TERMINAL.get());
        helper.assertFalse(b.menu().stillValid(b.player()), "sur un terminal ordinaire, le menu de fabrication est invalide");
        helper.succeed();
    }

    // --- le « + » de JEI : remplissage de la grille par CraftingTerminalFillPayload ---

    /** Des alternatives d'un exemplaire chacune, dans l'ordre. */
    private static List<ItemStack> alternatives(Item... items) {
        List<ItemStack> out = new ArrayList<>(items.length);
        for (Item item : items) {
            out.add(new ItemStack(item));
        }
        return out;
    }

    /** Un remplissage par le paquet, avec toutes ses gardes ; la cadence du joueur est d'abord effacee (plusieurs remplissages au meme tick, K13). */
    private static void fill(Bench b, int sets, List<List<ItemStack>> cases) {
        CraftRateLimiter.forget(b.player().getUUID());
        CraftingTerminalFillPayload.apply(b.player(), new CraftingTerminalFillPayload(7, cases, sets));
    }

    private static int itemEntities(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds()).size();
    }

    /** Deux cases [chene, bouleau] : la premiere prend le chene du reseau, la seconde (le reseau n'en a plus) le bouleau de l'inventaire. */
    @GameTest(template = "empty5")
    public static void fillTakesFromNetworkThenInventory(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_jei_sources");
        online(helper, b).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_PLANKS), false);
            b.player().getInventory().items.set(9, new ItemStack(Items.BIRCH_PLANKS, 5));
            List<ItemStack> planks = alternatives(Items.OAK_PLANKS, Items.BIRCH_PLANKS);
            fill(b, 1, List.of(planks, planks));
            helper.assertTrue(cell(b, 0).is(Items.OAK_PLANKS) && cell(b, 0).getCount() == 1, "case 0 : le chene du reseau : " + cell(b, 0));
            helper.assertTrue(cell(b, 1).is(Items.BIRCH_PLANKS) && cell(b, 1).getCount() == 1, "case 1 : le bouleau de l'inventaire : " + cell(b, 1));
            helper.assertTrue(countIn(b.player().getInventory(), Items.BIRCH_PLANKS) == 4, "l'inventaire garde 4 bouleaux : "
                    + countIn(b.player().getInventory(), Items.BIRCH_PLANKS));
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 0, "plus de chene au reseau : " + stock(helper, Items.OAK_PLANKS));
            helper.assertTrue(b.menu().getCarried().isEmpty(), "le curseur n'est pas touche");
        }).thenSucceed();
    }

    /**
     * L'ancienne grille (J5) : une pile qui ne sert pas va au reseau ; sans reseau ni place, elle revient dans sa case si elle est restee vide ;
     * sinon elle tombe aux pieds du joueur. Une case dont la pile convient deja la garde telle quelle. Rien ne se perd.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void fillReturnsOldGridFirst(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_jei_ancienne");
        List<ItemStack> disks = new ArrayList<>();
        online(helper, b).thenExecute(() -> {
            // 1) 5 pierres en case 0, la recette y veut du chene : le chene vient du reseau, les pierres y vont
            live(helper).insert(new ItemStack(Items.OAK_PLANKS), false);
            grid(b, Map.of(0, new ItemStack(Items.STONE, 5)));
            fill(b, 1, List.of(alternatives(Items.OAK_PLANKS)));
            helper.assertTrue(cell(b, 0).is(Items.OAK_PLANKS) && cell(b, 0).getCount() == 1, "1 chene en case 0 : " + cell(b, 0));
            helper.assertTrue(stock(helper, Items.STONE) == 5, "les 5 pierres au reseau : " + stock(helper, Items.STONE));
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 0 && itemEntities(helper) == 0, "le chene est pris, rien par terre");

            // 2) 5 pierres en case 0 et 3 chenes en case 1 ; reseau sans disque, inventaire plein ; la recette ne veut que du chene en case 1
            grid(b, Map.of(0, new ItemStack(Items.STONE, 5), 1, new ItemStack(Items.OAK_PLANKS, 3)));
            disks.addAll(removeDisks(helper));
            fillInventory(b.player());
            fill(b, 1, List.of(List.of(), alternatives(Items.OAK_PLANKS)));
            helper.assertTrue(cell(b, 1).is(Items.OAK_PLANKS) && cell(b, 1).getCount() == 3, "la case 1 garde ses 3 chenes : " + cell(b, 1));
            helper.assertTrue(cell(b, 0).is(Items.STONE) && cell(b, 0).getCount() == 5, "les 5 pierres reviennent en case 0, restee vide : " + cell(b, 0));
            helper.assertTrue(itemEntities(helper) == 0, "rien par terre : " + itemEntities(helper));

            // 3) toujours sans disque ; l'inventaire porte 36 piles de 64 chenes : le chene vient de l'inventaire, la case 0 n'est plus libre,
            // les pierres tombent aux pieds du joueur
            for (int i = 0; i < b.player().getInventory().items.size(); i++) {
                b.player().getInventory().items.set(i, new ItemStack(Items.OAK_PLANKS, 64));
            }
            grid(b, Map.of(0, new ItemStack(Items.STONE, 5), 1, ItemStack.EMPTY));
            fill(b, 1, List.of(alternatives(Items.OAK_PLANKS)));
            helper.assertTrue(cell(b, 0).is(Items.OAK_PLANKS) && cell(b, 0).getCount() == 1, "1 chene en case 0 : " + cell(b, 0));
            helper.assertTrue(countIn(b.player().getInventory(), Items.OAK_PLANKS) == 36 * 64 - 1, "l'inventaire en a un de moins : "
                    + countIn(b.player().getInventory(), Items.OAK_PLANKS));
            helper.assertTrue(onTheGround(helper, Items.STONE) == 5, "les 5 pierres aux pieds du joueur : " + onTheGround(helper, Items.STONE));
            putDisksBack(helper, disks);
            helper.assertTrue(stock(helper, Items.STONE) == 5, "le reseau a toujours les pierres du premier remplissage");
        }).thenSucceed();
    }

    /**
     * Une pile mise de cote sert d'abord une autre case (K4) : une pierre en case 0, une recette qui la veut en case 4, sans reseau ni place
     * dans l'inventaire. La meme pierre passe en case 4 ; rendre d'abord la grille la ferait tomber.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void fillReusesDisplacedStacks(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_jei_reutilise");
        List<ItemStack> disks = new ArrayList<>();
        online(helper, b).thenExecute(() -> {
            grid(b, Map.of(0, new ItemStack(Items.STONE)));
            disks.addAll(removeDisks(helper));
            fillInventory(b.player());
            List<ItemStack> inventory = b.player().getInventory().items.stream().map(ItemStack::copy).toList();
            fill(b, 1, List.of(List.of(), List.of(), List.of(), List.of(), alternatives(Items.STONE)));
            helper.assertTrue(cell(b, 4).is(Items.STONE) && cell(b, 4).getCount() == 1, "la pierre de la case 0 est en case 4 : " + cell(b, 4));
            helper.assertTrue(cell(b, 0).isEmpty(), "la case 0 est vide : " + cell(b, 0));
            helper.assertTrue(itemEntities(helper) == 0, "rien par terre : " + itemEntities(helper));
            for (int i = 0; i < inventory.size(); i++) {
                helper.assertTrue(ItemStack.matches(inventory.get(i), b.player().getInventory().items.get(i)), "l'inventaire est inchange : case " + i);
            }
            putDisksBack(helper, disks);
        }).thenSucceed();
    }

    /**
     * Maj + « + » (J4) : le plus de jeux entiers possible, quand chaque case de la recette est remplie. Quatre cases de chene et 10 au reseau :
     * 2 par case, 2 restent. Un seau de lait (qui ne s'empile pas) reste a 1 et laisse le sucre aller a 10. Sans Maj : un objet par case. Une
     * case qui reste vide (K12) : un seul jeu.
     */
    @GameTest(template = "empty5")
    public static void fillShiftFillsWholeSets(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_jei_jeux");
        online(helper, b).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 10), false);
            List<ItemStack> oak = alternatives(Items.OAK_PLANKS);
            fill(b, 64, List.of(oak, oak, List.of(), oak, oak));
            for (int i : new int[] {0, 1, 3, 4}) {
                helper.assertTrue(cell(b, i).is(Items.OAK_PLANKS) && cell(b, i).getCount() == 2, "2 chenes en case " + i + " : " + cell(b, i));
            }
            helper.assertTrue(cell(b, 2).isEmpty(), "la case 2 n'est pas de la recette");
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 2, "2 chenes restent au reseau : " + stock(helper, Items.OAK_PLANKS));
            b.menu().clickMenuButton(b.player(), CraftingTerminalMenu.BUTTON_CLEAR_TO_NETWORK);

            // le seau de lait ne s'empile pas : il reste a 1 et ne limite pas le sucre
            for (int i = 0; i < 3; i++) {
                live(helper).insert(new ItemStack(Items.MILK_BUCKET), false);
            }
            live(helper).insert(new ItemStack(Items.SUGAR, 10), false);
            List<List<ItemStack>> cake = List.of(alternatives(Items.MILK_BUCKET), alternatives(Items.SUGAR));
            fill(b, 64, cake);
            helper.assertTrue(cell(b, 0).is(Items.MILK_BUCKET) && cell(b, 0).getCount() == 1, "1 seau de lait : " + cell(b, 0));
            helper.assertTrue(cell(b, 1).is(Items.SUGAR) && cell(b, 1).getCount() == 10, "10 sucres : " + cell(b, 1));
            helper.assertTrue(stock(helper, Items.SUGAR) == 0 && stock(helper, Items.MILK_BUCKET) == 2, "tout le sucre, un seul seau");
            b.menu().clickMenuButton(b.player(), CraftingTerminalMenu.BUTTON_CLEAR_TO_NETWORK);

            // sans Maj : un jeu
            fill(b, 1, cake);
            helper.assertTrue(cell(b, 0).getCount() == 1 && cell(b, 1).is(Items.SUGAR) && cell(b, 1).getCount() == 1, "un objet par case : "
                    + cell(b, 0) + " " + cell(b, 1));
            b.menu().clickMenuButton(b.player(), CraftingTerminalMenu.BUTTON_CLEAR_TO_NETWORK);

            // une case reste vide (aucun diamant) : un seul jeu, malgre les 10 chenes
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 10, "les chenes sont revenus : " + stock(helper, Items.OAK_PLANKS));
            fill(b, 64, List.of(oak, alternatives(Items.DIAMOND)));
            helper.assertTrue(cell(b, 0).is(Items.OAK_PLANKS) && cell(b, 0).getCount() == 1, "1 seul chene : " + cell(b, 0));
            helper.assertTrue(cell(b, 1).isEmpty(), "la case du diamant reste vide");
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 9, "9 chenes au reseau : " + stock(helper, Items.OAK_PLANKS));
        }).thenSucceed();
    }

    /**
     * Les gardes du paquet : un autre identifiant, le menu d'un terminal simple, un joueur trop loin ou spectateur ne changent rien (grille,
     * reseau, inventaire). La cadence (K13) : un remplissage par tick et par joueur ; le second du meme tick ne fait rien.
     */
    @GameTest(template = "empty5")
    public static void fillPayloadIgnoresForeignMenu(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_jei_etranger");
        online(helper, b).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 2), false);
            grid(b, Map.of(0, new ItemStack(Items.STONE, 3)));
            b.player().getInventory().items.set(9, new ItemStack(Items.OAK_PLANKS, 5));
            List<ItemStack> inventory = b.player().getInventory().items.stream().map(ItemStack::copy).toList();
            List<List<ItemStack>> oak = List.of(alternatives(Items.OAK_PLANKS));
            CraftRateLimiter.forget(b.player().getUUID());
            Runnable unchanged = () -> {
                helper.assertTrue(cell(b, 0).is(Items.STONE) && cell(b, 0).getCount() == 3, "la grille est inchangee : " + cell(b, 0));
                helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 2 && stock(helper, Items.STONE) == 0, "le reseau est inchange");
                for (int i = 0; i < inventory.size(); i++) {
                    helper.assertTrue(ItemStack.matches(inventory.get(i), b.player().getInventory().items.get(i)), "l'inventaire est inchange : case " + i);
                }
            };

            CraftingTerminalFillPayload.apply(b.player(), new CraftingTerminalFillPayload(8, oak, 1));
            unchanged.run();
            AbstractContainerMenu crafting = b.player().containerMenu;
            b.player().containerMenu = new TerminalMenu(7, b.player().getInventory(), helper.absolutePos(CRAFT_TERMINAL));
            CraftingTerminalFillPayload.apply(b.player(), new CraftingTerminalFillPayload(7, oak, 1));
            unchanged.run();
            b.player().containerMenu = crafting;
            Vec3 far = helper.absoluteVec(new Vec3(1.5, 1, 14.5));
            b.player().moveTo(far.x, far.y, far.z);
            CraftingTerminalFillPayload.apply(b.player(), new CraftingTerminalFillPayload(7, oak, 1));
            unchanged.run();
            Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
            b.player().moveTo(near.x, near.y, near.z);
            b.player().setGameMode(GameType.SPECTATOR);
            CraftingTerminalFillPayload.apply(b.player(), new CraftingTerminalFillPayload(7, oak, 1));
            unchanged.run();
            b.player().setGameMode(GameType.SURVIVAL);

            // la cadence : les refus ne l'ont pas usee ; le premier remplissage du tick passe, le second non
            CraftingTerminalFillPayload.apply(b.player(), new CraftingTerminalFillPayload(7, oak, 1));
            helper.assertTrue(cell(b, 0).is(Items.OAK_PLANKS) && stock(helper, Items.OAK_PLANKS) == 1, "le premier remplissage passe : " + cell(b, 0));
            b.terminal().grid().setStackInSlot(0, ItemStack.EMPTY);
            CraftingTerminalFillPayload.apply(b.player(), new CraftingTerminalFillPayload(7, oak, 1));
            helper.assertTrue(cell(b, 0).isEmpty() && stock(helper, Items.OAK_PLANKS) == 1, "le second, au meme tick, ne fait rien : " + cell(b, 0));
            CraftRateLimiter.forget(b.player().getUUID());
            CraftingTerminalFillPayload.apply(b.player(), new CraftingTerminalFillPayload(7, oak, 1));
            helper.assertTrue(cell(b, 0).is(Items.OAK_PLANKS) && stock(helper, Items.OAK_PLANKS) == 0, "la cadence effacee, il remplit : " + cell(b, 0));
        }).thenSucceed();
    }

    /** Ecrit le paquet a la main (cases par {@code casesCodec}), puis le decode par le vrai codec ; {@code null} si le decodage refuse. */
    private static CraftingTerminalFillPayload decode(GameTestHelper helper, StreamCodec<RegistryFriendlyByteBuf, List<List<ItemStack>>> casesCodec,
                                                     List<List<ItemStack>> cases, int sets) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            ByteBufCodecs.VAR_INT.encode(buf, 7);
            casesCodec.encode(buf, cases);
            ByteBufCodecs.VAR_INT.encode(buf, sets);
            return CraftingTerminalFillPayload.STREAM_CODEC.decode(buf);
        } catch (RuntimeException refused) {
            return null;
        } finally {
            buf.release();
        }
    }

    /**
     * Le paquet est borne : plus de 9 cases ou plus de 32 alternatives sont refuses au decodage ; {@code sets} est ramene a [1, 64] au
     * constructeur comme au decodage ; une alternative de 64 chenes n'en fait prendre qu'un.
     */
    @GameTest(template = "empty5")
    public static void fillPayloadDecodeIsBounded(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_jei_bornes");
        StreamCodec<RegistryFriendlyByteBuf, List<List<ItemStack>>> unbounded = ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list())
                .apply(ByteBufCodecs.list());
        List<ItemStack> sticks = new ArrayList<>();
        for (int i = 0; i < 33; i++) {
            sticks.add(new ItemStack(Items.STICK));
        }
        helper.assertTrue(decode(helper, unbounded, Collections.nCopies(10, alternatives(Items.OAK_PLANKS)), 1) == null, "10 cases : refuse");
        helper.assertTrue(decode(helper, unbounded, List.of(sticks), 1) == null, "33 alternatives : refuse");
        CraftingTerminalFillPayload full = decode(helper, unbounded, Collections.nCopies(9, sticks.subList(0, 32)), 64);
        helper.assertTrue(full != null && full.cases().size() == 9 && full.cases().get(8).size() == 32 && full.sets() == 64, "9 cases de 32 : acceptees");

        helper.assertTrue(new CraftingTerminalFillPayload(7, List.of(), 0).sets() == 1, "0 jeu : ramene a 1");
        helper.assertTrue(new CraftingTerminalFillPayload(7, List.of(), 999).sets() == 64, "999 jeux : ramenes a 64");
        CraftingTerminalFillPayload zero = decode(helper, unbounded, List.of(), 0);
        CraftingTerminalFillPayload many = decode(helper, unbounded, List.of(), 999);
        helper.assertTrue(zero != null && zero.sets() == 1 && many != null && many.sets() == 64, "au decodage aussi : "
                + (zero == null ? null : zero.sets()) + ", " + (many == null ? null : many.sets()));

        online(helper, b).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 64), false);
            fill(b, 1, List.of(List.of(new ItemStack(Items.OAK_PLANKS, 64))));
            helper.assertTrue(cell(b, 0).is(Items.OAK_PLANKS) && cell(b, 0).getCount() == 1, "un seul chene pris : " + cell(b, 0));
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 63, "63 restent au reseau : " + stock(helper, Items.OAK_PLANKS));
        }).thenSucceed();
    }

    /**
     * En creatif, inventaire plein et reseau plein (sans disque) : {@code Inventory.add} effacerait la pile qui ne tient pas. Une pile mise de
     * cote revient dans sa case restee vide, l'autre (sa case a pris du chene) tombe aux pieds du joueur : rien ne disparait.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void fillInCreativeNeverVoidsAStack(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_jei_creatif", GameType.CREATIVE);
        List<ItemStack> disks = new ArrayList<>();
        online(helper, b).thenExecute(() -> {
            helper.assertTrue(b.player().hasInfiniteMaterials(), "le joueur est en creatif");
            disks.addAll(removeDisks(helper));
            for (int i = 0; i < b.player().getInventory().items.size(); i++) {
                b.player().getInventory().items.set(i, new ItemStack(Items.OAK_PLANKS, 64));
            }
            grid(b, Map.of(0, new ItemStack(Items.STONE, 5), 1, new ItemStack(Items.DIRT, 3)));
            fill(b, 1, List.of(alternatives(Items.OAK_PLANKS), alternatives(Items.DIAMOND)));
            helper.assertTrue(cell(b, 0).is(Items.OAK_PLANKS) && cell(b, 0).getCount() == 1, "1 chene en case 0 : " + cell(b, 0));
            helper.assertTrue(cell(b, 1).is(Items.DIRT) && cell(b, 1).getCount() == 3, "la terre revient en case 1, restee vide : " + cell(b, 1));
            helper.assertTrue(onTheGround(helper, Items.STONE) == 5, "les 5 pierres aux pieds du joueur : " + onTheGround(helper, Items.STONE));
            helper.assertTrue(itemEntities(helper) == 1, "rien d'autre par terre : " + itemEntities(helper));
            helper.assertTrue(countIn(b.player().getInventory(), Items.OAK_PLANKS) == 36 * 64 - 1, "l'inventaire a donne un chene : "
                    + countIn(b.player().getInventory(), Items.OAK_PLANKS));
            putDisksBack(helper, disks);
        }).thenSucceed();
    }

    /**
     * Reseau hors ligne (ordinateur central sans energie) : rien n'en sort, rien n'y entre. Le chene vient de l'inventaire ; les piles mises
     * de cote vont a l'inventaire tant qu'il a de la place, puis dans leur case si elle est restee vide, puis aux pieds du joueur.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void fillWithOfflineNetworkUsesInventoryThenCaseThenFeet(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_jei_hors_ligne");
        StorageControllerBlockEntity controller = helper.getBlockEntity(StorageGameTests.CONTROLLER);
        online(helper, b).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 10), false);
            grid(b, Map.of(0, new ItemStack(Items.STONE, 5), 1, new ItemStack(Items.GRAVEL, 3), 4, new ItemStack(Items.DIRT, 2)));
            b.player().getInventory().items.set(0, new ItemStack(Items.OAK_PLANKS, 2));
            for (int i = 1; i < b.player().getInventory().items.size(); i++) {
                b.player().getInventory().items.set(i, new ItemStack(Items.COBBLESTONE, 64));
            }
            controller.getEnergy().setStored(0);
        }).thenWaitUntil(() -> helper.assertFalse(live(helper).isActive(), "le reseau est hors ligne")).thenExecute(() -> {
            fill(b, 1, List.of(alternatives(Items.OAK_PLANKS), alternatives(Items.OAK_PLANKS)));
            helper.assertTrue(cell(b, 0).is(Items.OAK_PLANKS) && cell(b, 0).getCount() == 1, "case 0 : un chene de l'inventaire : " + cell(b, 0));
            helper.assertTrue(cell(b, 1).is(Items.OAK_PLANKS) && cell(b, 1).getCount() == 1, "case 1 : l'autre chene de l'inventaire : " + cell(b, 1));
            ItemStack first = b.player().getInventory().items.get(0);
            helper.assertTrue(first.is(Items.STONE) && first.getCount() == 5, "les pierres prennent la case liberee de l'inventaire : " + first);
            helper.assertTrue(cell(b, 4).is(Items.DIRT) && cell(b, 4).getCount() == 2, "la terre revient en case 4, restee vide : " + cell(b, 4));
            helper.assertTrue(onTheGround(helper, Items.GRAVEL) == 3, "le gravier (sa case a pris du chene) aux pieds du joueur : "
                    + onTheGround(helper, Items.GRAVEL));
            helper.assertTrue(itemEntities(helper) == 1, "rien d'autre par terre : " + itemEntities(helper));
            helper.assertTrue(countIn(b.player().getInventory(), Items.COBBLESTONE) == 35 * 64, "la pierre taillee ne bouge pas");
            controller.getEnergy().setStored(StorageControllerBlockEntity.CAPACITY);
        }).thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "le reseau est revenu")).thenExecute(() -> {
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 10, "le reseau garde ses 10 chenes : " + stock(helper, Items.OAK_PLANKS));
            for (Item item : List.of(Items.STONE, Items.GRAVEL, Items.DIRT)) {
                helper.assertTrue(stock(helper, item) == 0, "rien n'est entre au reseau : " + item);
            }
        }).thenSucceed();
    }

    // --- le terminal de fabrication sans fil : la grille rangee sur l'objet tenu ---

    record WirelessBench(ServerPlayer player, WirelessCraftingTerminalMenu menu, StorageNetwork network) {}

    /**
     * Le reseau, un joueur factice a 2 blocs de l'ordinateur central, sa case {@code hotbar} choisie, et dans la main {@code hand} un
     * terminal de fabrication sans fil relie a l'ordinateur central (1 000 FE) ; son menu (identifiant 7) dans {@code containerMenu}. Pas de
     * broadcastChanges : la premiere decharge d'energie est celle que le test declenche (K19).
     */
    static WirelessBench wireless(GameTestHelper helper, String name, InteractionHand hand, int hotbar) {
        return wireless(helper, StorageGameTests.buildNetwork(helper), name, hand, hotbar);
    }

    /** Comme {@link #wireless(GameTestHelper, String, InteractionHand, int)}, sur un reseau deja construit (un second joueur du meme test). */
    private static WirelessBench wireless(GameTestHelper helper, StorageNetwork network, String name, InteractionHand hand, int hotbar) {
        ServerPlayer player = fakePlayer(helper, name, GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(0.5, 1, 3.5));
        player.moveTo(near.x, near.y, near.z);
        player.getInventory().selected = hotbar;
        player.setItemInHand(hand, linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 1_000));
        WirelessCraftingTerminalMenu menu = new WirelessCraftingTerminalMenu(7, player.getInventory(), helper.absolutePos(StorageGameTests.CONTROLLER), hand);
        player.containerMenu = menu;
        return new WirelessBench(player, menu, network);
    }

    /** Un terminal sans fil (simple ou de fabrication) relie a l'ordinateur central du reseau de test, avec cette energie. */
    private static ItemStack linked(GameTestHelper helper, Item item, int energy) {
        ItemStack stack = new ItemStack(item);
        stack.set(PikoDataComponents.ENERGY.get(), energy);
        stack.set(PikoDataComponents.WIRELESS_LINK.get(), GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(StorageGameTests.CONTROLLER)));
        return stack;
    }

    /** Une case de la grille du menu sans fil (cote serveur : la grille rangee sur l'objet). */
    private static ItemStack cell(WirelessBench w, int index) {
        return w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST + index).getItem();
    }

    /** Un remplissage par le paquet, cadence effacee d'abord (K13). */
    private static void fill(WirelessBench w, int sets, List<List<ItemStack>> cases) {
        CraftRateLimiter.forget(w.player().getUUID());
        CraftingTerminalFillPayload.apply(w.player(), new CraftingTerminalFillPayload(w.menu().containerId, cases, sets));
    }

    /** La grille rangee sur l'objet : les neuf cases du composant, vides comprises ; vide sans composant. */
    private static List<ItemStack> storedGrid(ItemStack terminal) {
        ItemContainerContents stored = terminal.get(PikoDataComponents.CRAFTING_GRID.get());
        List<ItemStack> cells = new ArrayList<>();
        for (int i = 0; i < CraftingTerminalBlockEntity.SLOTS; i++) {
            cells.add(stored == null || i >= stored.getSlots() ? ItemStack.EMPTY : stored.getStackInSlot(i));
        }
        return cells;
    }

    /** Une planche de chene en cases 1 et 4 (la colonne du milieu : des batons), rien ailleurs. */
    private static boolean planksInOneAndFour(List<ItemStack> cells) {
        for (int i = 0; i < cells.size(); i++) {
            boolean plank = i == 1 || i == 4;
            if (plank ? !(cells.get(i).is(Items.OAK_PLANKS) && cells.get(i).getCount() == 1) : !cells.get(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static List<ItemStack> menuGrid(CraftingTerminalMenu menu) {
        List<ItemStack> cells = new ArrayList<>();
        for (int i = 0; i < CraftingTerminalBlockEntity.SLOTS; i++) {
            cells.add(menu.getSlot(CraftingTerminalMenu.GRID_FIRST + i).getItem());
        }
        return cells;
    }

    /**
     * La grille est rangee sur l'objet : deux planches posees dans le menu sont ecrites sur l'objet, a leur place ; le menu ferme puis rouvert
     * les retrouve, sans rien faire tomber ni rien rendre a l'inventaire ou au reseau. Le bouton « vers l'inventaire » vide la grille et l'objet
     * perd son composant. Un Q force (l'objet lache, menu ouvert) : le menu n'est plus valide, l'objet au sol porte la grille, et une case
     * changee ensuite n'ecrit rien sur lui. Detruit au sol (K8), il rend sa grille : 2 planches a sa place. Enfin la mort
     * ({@link Inventory#dropAll}, ce que fait le vanilla) : la pile elle-meme part au sol avec sa grille, le menu n'est plus valide, il n'a
     * plus de reseau et ne decharge plus l'objet, et le fermer ne change pas la grille.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void wirelessCraftingGridStaysOnTheItem(GameTestHelper helper) {
        WirelessBench w = wireless(helper, "piko_fab_sf_grille", InteractionHand.MAIN_HAND, 0);
        Inventory inventory = w.player().getInventory();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau en ligne")).thenExecute(() -> {
            ItemStack held = inventory.getItem(0);
            w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST + 1).set(new ItemStack(Items.OAK_PLANKS));
            w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST + 4).set(new ItemStack(Items.OAK_PLANKS));
            w.menu().broadcastChanges();
            ItemStack result = w.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem();
            helper.assertTrue(result.is(Items.STICK) && result.getCount() == 4, "l'apercu : 4 batons : " + result);
            helper.assertTrue(planksInOneAndFour(storedGrid(held)), "l'objet porte les deux planches, a leur place : " + storedGrid(held));

            // ferme puis rouvert : la grille est la, rien n'est tombe ni rendu
            w.menu().removed(w.player());
            WirelessCraftingTerminalMenu reopened = new WirelessCraftingTerminalMenu(8, inventory, helper.absolutePos(StorageGameTests.CONTROLLER),
                    InteractionHand.MAIN_HAND);
            w.player().containerMenu = reopened;
            helper.assertTrue(planksInOneAndFour(menuGrid(reopened)), "le menu rouvert retrouve les planches : " + menuGrid(reopened));
            ItemStack again = reopened.getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem();
            helper.assertTrue(again.is(Items.STICK) && again.getCount() == 4, "et l'apercu : " + again);
            helper.assertTrue(itemEntities(helper) == 0, "rien n'est tombe : " + itemEntities(helper));
            helper.assertTrue(countIn(inventory, Items.OAK_PLANKS) == 0 && stock(helper, Items.OAK_PLANKS) == 0,
                    "ni l'inventaire ni le reseau n'ont recu de planche");

            // vers l'inventaire : la grille se vide, l'objet n'a plus de grille
            helper.assertTrue(reopened.clickMenuButton(w.player(), CraftingTerminalMenu.BUTTON_CLEAR_TO_INVENTORY), "le bouton est connu");
            helper.assertTrue(countIn(inventory, Items.OAK_PLANKS) == 2, "2 planches dans l'inventaire : " + countIn(inventory, Items.OAK_PLANKS));
            helper.assertFalse(held.has(PikoDataComponents.CRAFTING_GRID.get()), "l'objet n'a plus de grille");

            // les planches reviennent dans la grille ; un Q force, menu ouvert : l'objet part au sol avec sa grille
            for (int i = 0; i < inventory.items.size(); i++) {
                if (inventory.items.get(i).is(Items.OAK_PLANKS)) {
                    inventory.items.set(i, ItemStack.EMPTY);
                }
            }
            reopened.getSlot(CraftingTerminalMenu.GRID_FIRST + 1).set(new ItemStack(Items.OAK_PLANKS));
            reopened.getSlot(CraftingTerminalMenu.GRID_FIRST + 4).set(new ItemStack(Items.OAK_PLANKS));
            w.player().drop(false);
            helper.assertTrue(inventory.getItem(0).isEmpty(), "la main est vide : " + inventory.getItem(0));
            helper.assertFalse(reopened.stillValid(w.player()), "l'objet lache, le menu n'est plus valide");
            List<ItemEntity> dropped = itemsOf(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get());
            helper.assertTrue(dropped.size() == 1, "un terminal au sol : " + dropped.size());
            ItemEntity entity = dropped.getFirst();
            helper.assertTrue(planksInOneAndFour(storedGrid(entity.getItem())), "l'objet au sol porte la grille : " + storedGrid(entity.getItem()));
            reopened.getSlot(CraftingTerminalMenu.GRID_FIRST + 7).set(new ItemStack(Items.OAK_PLANKS));
            helper.assertTrue(planksInOneAndFour(storedGrid(entity.getItem())), "une case changee ensuite n'ecrit rien sur l'objet au sol");
            reopened.getSlot(CraftingTerminalMenu.GRID_FIRST + 7).set(ItemStack.EMPTY);
            reopened.removed(w.player());

            // detruit au sol (K8) : il rend sa grille
            entity.hurt(helper.getLevel().damageSources().generic(), 10);
            helper.assertTrue(entity.isRemoved(), "l'objet est detruit");
            helper.assertTrue(onTheGround(helper, Items.OAK_PLANKS) == 2, "2 planches au sol a sa place : " + onTheGround(helper, Items.OAK_PLANKS));
            helper.assertTrue(itemsOf(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get()).isEmpty(), "plus de terminal au sol");

            // la mort : l'inventaire tombe tel quel, la pile du terminal comprise
            inventory.setItem(0, linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 1_000));
            ItemStack lost = inventory.getItem(0);
            WirelessCraftingTerminalMenu third = new WirelessCraftingTerminalMenu(9, inventory, helper.absolutePos(StorageGameTests.CONTROLLER),
                    InteractionHand.MAIN_HAND);
            w.player().containerMenu = third;
            third.getSlot(CraftingTerminalMenu.GRID_FIRST + 1).set(new ItemStack(Items.OAK_PLANKS));
            third.getSlot(CraftingTerminalMenu.GRID_FIRST + 4).set(new ItemStack(Items.OAK_PLANKS));
            inventory.dropAll();
            helper.assertFalse(third.stillValid(w.player()), "l'objet tombe, le menu n'est plus valide");
            // le tick avant la fermeture : l'objet au sol n'est plus le terminal du menu, ni reseau ni decharge
            helper.assertTrue("unlinked".equals(third.wirelessProblem()) && !third.contents().online(),
                    "l'objet hors de sa case : " + third.wirelessProblem());
            third.broadcastChanges();
            helper.assertTrue(WirelessTerminalItem.energy(lost) == 1_000, "l'objet au sol ne se decharge pas : " + WirelessTerminalItem.energy(lost));
            List<ItemEntity> fallen = itemsOf(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get());
            helper.assertTrue(fallen.size() == 1 && fallen.getFirst().getItem() == lost && planksInOneAndFour(storedGrid(lost)),
                    "la pile elle-meme au sol, avec sa grille : " + fallen.size());
            third.removed(w.player());
            helper.assertTrue(planksInOneAndFour(storedGrid(fallen.getFirst().getItem())), "fermer le menu ne change pas sa grille");
            helper.assertTrue(onTheGround(helper, Items.OAK_PLANKS) == 2, "aucune planche de plus au sol : " + onTheGround(helper, Items.OAK_PLANKS));
            fallen.getFirst().discard();
        }).thenSucceed();
    }

    /**
     * Hors de portee, le menu reste ouvert, la vue est vide et seul l'inventaire sert : le bouleau de l'inventaire remplit la case, le chene du
     * reseau n'est pas touche, le bouton « vers le reseau » rend le bouleau a l'inventaire, et l'energie ne baisse pas. Revenu, le reseau est
     * en ligne et la decharge reprend : 200 FE par seconde. Le terminal sans fil simple, lui, se ferme toujours hors de portee.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void wirelessCraftingOutOfRangeUsesOnlyTheInventory(GameTestHelper helper) {
        WirelessBench w = wireless(helper, "piko_fab_sf_portee", InteractionHand.MAIN_HAND, 0);
        Inventory inventory = w.player().getInventory();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau en ligne")).thenExecute(() -> {
            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 5), false);
            inventory.items.set(9, new ItemStack(Items.BIRCH_PLANKS, 3));
            Vec3 far = helper.absoluteVec(new Vec3(100.5, 1, 3.5));
            w.player().moveTo(far.x, far.y, far.z);
            helper.assertTrue(w.menu().stillValid(w.player()), "a 100 blocs, le menu reste ouvert");
            helper.assertTrue("too_far".equals(w.menu().wirelessProblem()), "le probleme : " + w.menu().wirelessProblem());
            helper.assertFalse(w.menu().contents().online(), "la vue est hors ligne");

            fill(w, 1, List.of(alternatives(Items.OAK_PLANKS, Items.BIRCH_PLANKS)));
            helper.assertTrue(cell(w, 0).is(Items.BIRCH_PLANKS) && cell(w, 0).getCount() == 1, "case 0 : le bouleau de l'inventaire : " + cell(w, 0));
            helper.assertTrue(countIn(inventory, Items.BIRCH_PLANKS) == 2, "l'inventaire garde 2 bouleaux : " + countIn(inventory, Items.BIRCH_PLANKS));
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 5, "le reseau garde ses 5 chenes : " + stock(helper, Items.OAK_PLANKS));

            w.menu().clickMenuButton(w.player(), CraftingTerminalMenu.BUTTON_CLEAR_TO_NETWORK);
            helper.assertTrue(cell(w, 0).isEmpty(), "la grille est vide");
            helper.assertTrue(countIn(inventory, Items.BIRCH_PLANKS) == 3, "le bouleau revient dans l'inventaire : " + countIn(inventory, Items.BIRCH_PLANKS));
            helper.assertTrue(stock(helper, Items.BIRCH_PLANKS) == 0, "rien au reseau : " + stock(helper, Items.BIRCH_PLANKS));

            w.menu().broadcastChanges();
            helper.assertTrue(WirelessTerminalItem.energy(inventory.getItem(0)) == 1_000, "pas de decharge sans reseau : "
                    + WirelessTerminalItem.energy(inventory.getItem(0)));
            TerminalMenu plain = new TerminalMenu(9, inventory, helper.absolutePos(StorageGameTests.CONTROLLER), InteractionHand.MAIN_HAND);
            helper.assertFalse(plain.stillValid(w.player()), "le terminal sans fil simple se ferme toujours hors de portee");

            Vec3 near = helper.absoluteVec(new Vec3(0.5, 1, 3.5));
            w.player().moveTo(near.x, near.y, near.z);
            helper.assertTrue(w.menu().wirelessProblem() == null, "revenu : plus de probleme : " + w.menu().wirelessProblem());
            helper.assertTrue(w.menu().contents().online(), "la vue est en ligne");
            w.menu().broadcastChanges();
            helper.assertTrue(WirelessTerminalItem.energy(inventory.getItem(0)) == 800, "10 FE/t x 20 : " + WirelessTerminalItem.energy(inventory.getItem(0)));
        }).thenSucceed();
    }

    /**
     * Pourquoi le reseau manque, et seulement l'inventaire sert : une liaison vers une autre dimension, a la meme position (le reseau d'ici ne
     * compte pas) dit « autre dimension » (sans carte interdimensionnelle) ; sans liaison, ou reliee a un autre bloc, « non relie » ; sans energie, « decharge ». Dans chaque
     * cas le menu reste valide, la vue est hors ligne, le « + » ne prend rien au reseau et l'objet ne se decharge pas. Tout redevenu normal,
     * la vue est en ligne et la decharge reprend. Le probleme vu du serveur part au client par une donnee vanilla du menu (le client n'a pas
     * toujours l'objet a jour : la main secondaire n'est pas une case du menu) : son numero suit chaque cas, et se relit en la meme cle.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void wirelessCraftingSaysWhyTheNetworkIsMissing(GameTestHelper helper) {
        WirelessBench w = wireless(helper, "piko_fab_sf_pourquoi", InteractionHand.MAIN_HAND, 0);
        Inventory inventory = w.player().getInventory();
        BlockPos controller = helper.absolutePos(StorageGameTests.CONTROLLER);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau en ligne")).thenExecute(() -> {
            ItemStack held = inventory.getItem(0);
            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 5), false);
            GlobalPos here = held.get(PikoDataComponents.WIRELESS_LINK.get());
            record Case(String problem, Runnable setUp) {}
            List<Case> cases = List.of(
                    new Case("other_dimension", () -> held.set(PikoDataComponents.WIRELESS_LINK.get(), GlobalPos.of(net.minecraft.world.level.Level.NETHER, controller))),
                    new Case("unlinked", () -> held.remove(PikoDataComponents.WIRELESS_LINK.get())),
                    new Case("unlinked", () -> held.set(PikoDataComponents.WIRELESS_LINK.get(), GlobalPos.of(here.dimension(), controller.above(3)))),
                    new Case("empty", () -> {
                        held.set(PikoDataComponents.WIRELESS_LINK.get(), here);
                        held.set(PikoDataComponents.ENERGY.get(), WirelessTerminalItem.COST_PER_TICK - 1);
                    }));
            // ce que le client recoit : la derniere valeur de la donnee du probleme (la premiere du menu ; ecoutee des le premier probleme,
            // pour ne rien decharger ici)
            int[] sent = {-1};
            net.minecraft.world.inventory.ContainerListener listener = new net.minecraft.world.inventory.ContainerListener() {
                @Override
                public void slotChanged(AbstractContainerMenu menu, int slot, ItemStack stack) {
                }

                @Override
                public void dataChanged(AbstractContainerMenu menu, int index, int value) {
                    if (index == 0) {
                        sent[0] = value;
                    }
                }
            };
            for (Case c : cases) {
                c.setUp().run();
                if (c == cases.get(0)) {
                    w.menu().addSlotListener(listener);
                }
                int energy = WirelessTerminalItem.energy(held);
                helper.assertTrue(c.problem().equals(w.menu().wirelessProblem()), c.problem() + " : " + w.menu().wirelessProblem());
                helper.assertTrue(c.problem().equals(TerminalMenu.problemOf(TerminalMenu.problemIndex(c.problem()))), c.problem() + " : se relit");
                helper.assertTrue(w.menu().stillValid(w.player()), c.problem() + " : le menu reste ouvert");
                helper.assertFalse(w.menu().contents().online(), c.problem() + " : la vue est hors ligne");
                fill(w, 1, List.of(List.of(new ItemStack(Items.OAK_PLANKS))));
                helper.assertTrue(cell(w, 0).isEmpty() && stock(helper, Items.OAK_PLANKS) == 5, c.problem() + " : rien n'est pris au reseau : " + cell(w, 0));
                w.menu().broadcastChanges();
                helper.assertTrue(WirelessTerminalItem.energy(held) == energy, c.problem() + " : pas de decharge : " + WirelessTerminalItem.energy(held));
                helper.assertTrue(sent[0] == TerminalMenu.problemIndex(c.problem()) && sent[0] > 0, c.problem() + " : envoye au client : " + sent[0]);
            }
            held.set(PikoDataComponents.ENERGY.get(), 1_000);
            helper.assertTrue(w.menu().wirelessProblem() == null && w.menu().contents().online(), "tout va bien : " + w.menu().wirelessProblem());
            w.menu().broadcastChanges();
            helper.assertTrue(WirelessTerminalItem.energy(held) == 800, "la decharge reprend : " + WirelessTerminalItem.energy(held));
            helper.assertTrue(sent[0] == TerminalMenu.problemIndex(null) && TerminalMenu.problemOf(sent[0]) == null, "plus de probleme envoye : " + sent[0]);
        }).thenSucceed();
    }

    /**
     * La case de l'objet tenu est verrouillee : aucun clic ne la prend (clic, Maj, Q, double clic), aucune touche numerique ni F ne la deplace
     * (sur une case de la grille ou sur une autre case de la barre, ni la souris sur elle), et le « + » qui la demande (la pile tenue elle-meme, composants compris,
     * K5) ne la prend pas. Dans l'autre main, la case 40 ne bouge pas non plus. Enfin (K1) : une autre pile du meme objet dans la case ferme
     * le menu, lui retire le reseau et ne recoit rien ; la grille s'ecrit sur la pile d'origine seulement. Le double clic, curseur charge
     * d'une pile qui s'assemblerait a l'objet tenu, ne le ramasse pas.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void heldWirelessCraftingTerminalIsLocked(GameTestHelper helper) {
        WirelessBench w = wireless(helper, "piko_fab_sf_verrou", InteractionHand.MAIN_HAND, 2);
        Inventory inventory = w.player().getInventory();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau en ligne")).thenExecute(() -> {
            ItemStack held = inventory.getItem(2);
            helper.assertTrue(w.menu().lockedSlot() == 2, "la case verrouillee : " + w.menu().lockedSlot());
            inventory.setItem(3, new ItemStack(Items.STONE));
            Runnable unmoved = () -> {
                helper.assertTrue(inventory.getItem(2) == held, "l'objet reste en case 2 : " + inventory.getItem(2));
                helper.assertTrue(inventory.getItem(3).is(Items.STONE), "la pierre reste en case 3 : " + inventory.getItem(3));
                helper.assertTrue(w.menu().getCarried().isEmpty(), "curseur vide : " + w.menu().getCarried());
                for (int i = 0; i < CraftingTerminalBlockEntity.SLOTS; i++) {
                    helper.assertTrue(cell(w, i).isEmpty(), "la grille est vide : case " + i + " " + cell(w, i));
                }
                helper.assertTrue(stock(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get()) == 0, "rien au reseau");
                helper.assertTrue(itemEntities(helper) == 0, "rien par terre : " + itemEntities(helper));
            };
            // double clic, curseur charge d'une pile qui s'assemblerait a celle de la case (l'objet recoit une pile de 2 pour l'occasion) : le
            // vanilla ramasse les piles pareilles de tout le menu, sauf d'une case qui refuse d'etre prise
            Integer maxStackBefore = held.get(DataComponents.MAX_STACK_SIZE);
            held.set(DataComponents.MAX_STACK_SIZE, 2);
            w.menu().setCarried(held.copy());
            w.menu().clicked(CraftingTerminalMenu.GRID_FIRST + 8, 0, ClickType.PICKUP_ALL, w.player());
            helper.assertTrue(inventory.getItem(2) == held && held.getCount() == 1 && w.menu().getCarried().getCount() == 1,
                    "le double clic ne ramasse pas l'objet tenu : case " + inventory.getItem(2) + ", curseur " + w.menu().getCarried());
            w.menu().setCarried(ItemStack.EMPTY);
            // la valeur d'avant remise par set (un remove retire le composant du prototype : la pile n'aurait plus de taille maximale propre)
            held.set(DataComponents.MAX_STACK_SIZE, maxStackBefore);
            for (ClickType type : List.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.THROW, ClickType.PICKUP_ALL)) {
                w.menu().clicked(27 + 2, 0, type, w.player());
                unmoved.run();
            }
            w.menu().clicked(CraftingTerminalMenu.GRID_FIRST, 2, ClickType.SWAP, w.player());
            unmoved.run();
            w.menu().clicked(27 + 3, 2, ClickType.SWAP, w.player());
            unmoved.run();
            // la touche numerique 4 ou F, la souris sur la case verrouillee : le vanilla demande a la case, qui refuse
            w.menu().clicked(27 + 2, 3, ClickType.SWAP, w.player());
            unmoved.run();
            w.menu().clicked(27 + 2, Inventory.SLOT_OFFHAND, ClickType.SWAP, w.player());
            unmoved.run();
            helper.assertTrue(w.player().getOffhandItem().isEmpty(), "la main secondaire reste vide : " + w.player().getOffhandItem());
            fill(w, 1, List.of(List.of(inventory.getItem(2).copyWithCount(1))));
            unmoved.run();

            // dans l'autre main : la case 40, que la touche F viserait
            WirelessBench left = wireless(helper, w.network(), "piko_fab_sf_verrou_gauche", InteractionHand.OFF_HAND, 0);
            ItemStack offhand = left.player().getOffhandItem();
            helper.assertTrue(left.menu().lockedSlot() == Inventory.SLOT_OFFHAND, "la case verrouillee : " + left.menu().lockedSlot());
            left.menu().clicked(CraftingTerminalMenu.GRID_FIRST, Inventory.SLOT_OFFHAND, ClickType.SWAP, left.player());
            helper.assertTrue(left.player().getOffhandItem() == offhand && cell(left, 0).isEmpty(), "la touche F ne deplace rien : " + cell(left, 0));

            // K1 : une autre pile du meme objet dans la case ferme le menu et ne recoit rien
            ItemStack copy = held.copy();
            inventory.setItem(2, copy);
            helper.assertFalse(w.menu().stillValid(w.player()), "une autre pile dans la case : le menu n'est plus valide");
            helper.assertTrue("unlinked".equals(w.menu().wirelessProblem()) && !w.menu().contents().online(),
                    "la pile d'origine hors de sa case : plus de reseau : " + w.menu().wirelessProblem());
            w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST).set(new ItemStack(Items.OAK_PLANKS));
            helper.assertFalse(copy.has(PikoDataComponents.CRAFTING_GRID.get()), "la copie ne recoit pas la grille");
            helper.assertTrue(storedGrid(held).getFirst().is(Items.OAK_PLANKS), "la grille va sur la pile d'origine : " + storedGrid(held));
        }).thenSucceed();
    }

    /** Un sac qui contient {@code diamonds} diamants. */
    private static ItemStack bundleOf(int diamonds) {
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, diamonds == 0 ? BundleContents.EMPTY : new BundleContents(List.of(new ItemStack(Items.DIAMOND, diamonds))));
        return bundle;
    }

    /** Les diamants d'un sac (0 pour tout autre objet). */
    private static int diamondsIn(ItemStack bundle) {
        BundleContents contents = bundle.get(DataComponents.BUNDLE_CONTENTS);
        return contents == null ? 0 : contents.itemCopyStream().filter(stack -> stack.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum();
    }

    /** Retire de l'inventaire tous les exemplaires de cet objet. */
    private static void takeAll(Inventory inventory, Item item) {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(item)) {
                inventory.setItem(i, ItemStack.EMPTY);
            }
        }
    }

    /**
     * Une pile de la grille changee sur place, sans passer par le gestionnaire (le sac : clic droit curseur vide, il rend son contenu ; curseur
     * plein, il le prend ; le vanilla ne finit que par {@code slot.setChanged()}) est ecrite sur l'objet. Sortis du sac, les 3 diamants sont
     * au curseur et le sac range dans l'objet est vide : ferme et rouvert, il l'est toujours, et il n'y a que 3 diamants. Remis depuis le
     * curseur : ferme et rouvert, ils sont dans le sac, et nulle part ailleurs.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void wirelessGridStackChangedInPlaceIsWritten(GameTestHelper helper) {
        WirelessBench w = wireless(helper, "piko_fab_sf_sac", InteractionHand.MAIN_HAND, 0);
        Inventory inventory = w.player().getInventory();
        BlockPos controller = helper.absolutePos(StorageGameTests.CONTROLLER);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau en ligne")).thenExecute(() -> {
            ItemStack held = inventory.getItem(0);
            w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST).set(bundleOf(3));
            helper.assertTrue(diamondsIn(storedGrid(held).getFirst()) == 3, "le sac de 3 diamants est range dans l'objet");

            // sortir : clic droit, curseur vide
            w.menu().clicked(CraftingTerminalMenu.GRID_FIRST, 1, ClickType.PICKUP, w.player());
            helper.assertTrue(w.menu().getCarried().is(Items.DIAMOND) && w.menu().getCarried().getCount() == 3,
                    "3 diamants au curseur : " + w.menu().getCarried());
            helper.assertTrue(diamondsIn(storedGrid(held).getFirst()) == 0, "le sac range dans l'objet est vide : " + storedGrid(held).getFirst());
            w.menu().removed(w.player());
            WirelessCraftingTerminalMenu reopened = new WirelessCraftingTerminalMenu(8, inventory, controller, InteractionHand.MAIN_HAND);
            w.player().containerMenu = reopened;
            ItemStack bag = reopened.getSlot(CraftingTerminalMenu.GRID_FIRST).getItem();
            helper.assertTrue(bag.is(Items.BUNDLE) && diamondsIn(bag) == 0, "rouvert, le sac est vide : " + bag);
            helper.assertTrue(countIn(inventory, Items.DIAMOND) == 3 && itemEntities(helper) == 0,
                    "3 diamants en tout, dans l'inventaire : " + countIn(inventory, Items.DIAMOND));

            // remettre : clic droit, les 3 diamants au curseur
            takeAll(inventory, Items.DIAMOND);
            reopened.setCarried(new ItemStack(Items.DIAMOND, 3));
            reopened.clicked(CraftingTerminalMenu.GRID_FIRST, 1, ClickType.PICKUP, w.player());
            helper.assertTrue(reopened.getCarried().isEmpty(), "le curseur est vide : " + reopened.getCarried());
            helper.assertTrue(diamondsIn(storedGrid(held).getFirst()) == 3, "le sac range dans l'objet a les 3 diamants : " + storedGrid(held).getFirst());
            reopened.removed(w.player());
            WirelessCraftingTerminalMenu third = new WirelessCraftingTerminalMenu(9, inventory, controller, InteractionHand.MAIN_HAND);
            w.player().containerMenu = third;
            helper.assertTrue(diamondsIn(third.getSlot(CraftingTerminalMenu.GRID_FIRST).getItem()) == 3 && countIn(inventory, Items.DIAMOND) == 0
                    && itemEntities(helper) == 0, "rouvert, les 3 diamants sont dans le sac, et nulle part ailleurs");
        }).thenSucceed();
    }

    /**
     * Le meme sac dans la grille du terminal pose : sa revision monte (l'apercu suit) et le bloc est marque a sauver, dans les deux sens ;
     * la grille sauvee puis relue a le sac tel qu'il est.
     */
    @GameTest(template = "empty5")
    public static void craftingTerminalGridStackChangedInPlaceIsSaved(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_sac");
        b.terminal().grid().setStackInSlot(0, bundleOf(3));
        b.menu().broadcastChanges();
        var chunk = helper.getLevel().getChunkAt(helper.absolutePos(CRAFT_TERMINAL));
        var registries = helper.getLevel().registryAccess();

        chunk.setUnsaved(false);
        int before = b.terminal().revision();
        click(b, CraftingTerminalMenu.GRID_FIRST, 1, ClickType.PICKUP);
        helper.assertTrue(b.menu().getCarried().is(Items.DIAMOND) && b.menu().getCarried().getCount() == 3, "3 diamants au curseur : " + b.menu().getCarried());
        helper.assertTrue(b.terminal().revision() != before, "sortis : la revision du bloc monte");
        helper.assertTrue(chunk.isUnsaved(), "sortis : le bloc est marque a sauver");
        helper.setBlock(SECOND, PikoBlocks.CRAFTING_TERMINAL.get());
        CraftingTerminalBlockEntity second = helper.getBlockEntity(SECOND);
        second.loadWithComponents(b.terminal().saveWithoutMetadata(registries), registries);
        helper.assertTrue(second.grid().getStackInSlot(0).is(Items.BUNDLE) && diamondsIn(second.grid().getStackInSlot(0)) == 0,
                "la grille sauvee a le sac vide : " + second.grid().getStackInSlot(0));

        chunk.setUnsaved(false);
        before = b.terminal().revision();
        click(b, CraftingTerminalMenu.GRID_FIRST, 1, ClickType.PICKUP);
        helper.assertTrue(b.menu().getCarried().isEmpty() && diamondsIn(cell(b, 0)) == 3, "remis dans le sac : " + cell(b, 0));
        helper.assertTrue(b.terminal().revision() != before, "remis : la revision du bloc monte");
        helper.assertTrue(chunk.isUnsaved(), "remis : le bloc est marque a sauver");
        helper.succeed();
    }

    /**
     * La meme boucle que le terminal pose, sur la grille de l'objet : Espace (tout fabriquer) avec 10 planches au reseau donne 24 batons et
     * vide la grille, et l'objet perd son composant ; Maj avec 100 planches donne une pile de 64 batons, 68 planches restent, et la grille
     * {0 : 1, 3 : 1} est celle de l'objet ; un clic donne 4 batons au curseur.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void wirelessCraftingLoopWorksLikeTheBlock(GameTestHelper helper) {
        WirelessBench w = wireless(helper, "piko_fab_sf_boucle", InteractionHand.MAIN_HAND, 0);
        Inventory inventory = w.player().getInventory();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau en ligne")).thenExecute(() -> {
            ItemStack held = inventory.getItem(0);
            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 10), false);
            w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST).set(new ItemStack(Items.OAK_PLANKS));
            w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST + 3).set(new ItemStack(Items.OAK_PLANKS));
            helper.assertTrue(w.menu().clickMenuButton(w.player(), CraftingTerminalMenu.BUTTON_CRAFT_ALL), "le bouton est connu");
            helper.assertTrue(countIn(inventory, Items.STICK) == 24, "24 batons : " + countIn(inventory, Items.STICK));
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 0, "plus de planche au reseau : " + stock(helper, Items.OAK_PLANKS));
            for (int i = 0; i < CraftingTerminalBlockEntity.SLOTS; i++) {
                helper.assertTrue(cell(w, i).isEmpty(), "la grille est vide : case " + i + " " + cell(w, i));
            }
            helper.assertFalse(held.has(PikoDataComponents.CRAFTING_GRID.get()), "l'objet n'a plus de grille");

            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 100), false);
            w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST).set(new ItemStack(Items.OAK_PLANKS));
            w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST + 3).set(new ItemStack(Items.OAK_PLANKS));
            w.menu().clicked(CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE, w.player());
            helper.assertTrue(countIn(inventory, Items.STICK) == 24 + 64, "64 batons de plus : " + countIn(inventory, Items.STICK));
            helper.assertTrue(stock(helper, Items.OAK_PLANKS) == 68, "68 planches au reseau : " + stock(helper, Items.OAK_PLANKS));
            List<ItemStack> stored = storedGrid(held);
            for (int i = 0; i < CraftingTerminalBlockEntity.SLOTS; i++) {
                boolean plank = i == 0 || i == 3;
                helper.assertTrue(plank ? cell(w, i).is(Items.OAK_PLANKS) && cell(w, i).getCount() == 1 : cell(w, i).isEmpty(), "case " + i + " : " + cell(w, i));
                helper.assertTrue(ItemStack.matches(stored.get(i), cell(w, i)), "l'objet porte la meme case " + i + " : " + stored.get(i));
            }
            w.menu().clicked(CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP, w.player());
            helper.assertTrue(w.menu().getCarried().is(Items.STICK) && w.menu().getCarried().getCount() == 4, "4 batons au curseur : " + w.menu().getCarried());
        }).thenSucceed();
    }

    /**
     * La recette d'amelioration : terminal sans fil, etabli et circuit avance donnent un terminal de fabrication sans fil qui garde la liaison,
     * l'energie et le nom. Le terminal pose (K7) montre le meme objet en resultat. Un terminal de fabrication sans fil a la place du terminal
     * sans fil ne fait rien. Le nouvel objet a la batterie du terminal sans fil.
     */
    @GameTest(template = "empty5")
    public static void wirelessUpgradeKeepsLinkAndEnergy(GameTestHelper helper) {
        var level = helper.getLevel();
        ItemStack terminal = linked(helper, PikoItems.WIRELESS_TERMINAL.get(), 1_234);
        terminal.set(DataComponents.CUSTOM_NAME, Component.literal("Poche"));
        List<ItemStack> cells = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
        cells.set(0, terminal.copy());
        cells.set(1, new ItemStack(Items.CRAFTING_TABLE));
        cells.set(2, new ItemStack(PikoItems.ADVANCED_CIRCUIT.get()));
        CraftingInput input = CraftingInput.of(3, 3, cells);
        var found = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        helper.assertTrue(found.isPresent() && found.get().id().equals(Piko.id("wireless_crafting_terminal")),
                "la recette d'amelioration : " + found.map(RecipeHolder::id));
        helper.assertTrue(found.get().value() instanceof WirelessUpgradeRecipe, "une WirelessUpgradeRecipe : " + found.get().value());
        ItemStack upgraded = found.get().value().assemble(input, level.registryAccess());
        helper.assertTrue(upgraded.is(PikoItems.WIRELESS_CRAFTING_TERMINAL.get()) && upgraded.getCount() == 1, "un terminal de fabrication sans fil : " + upgraded);
        helper.assertTrue(terminal.get(PikoDataComponents.WIRELESS_LINK.get()).equals(upgraded.get(PikoDataComponents.WIRELESS_LINK.get())),
                "meme liaison : " + upgraded.get(PikoDataComponents.WIRELESS_LINK.get()));
        helper.assertTrue(WirelessTerminalItem.energy(upgraded) == 1_234, "meme energie : " + WirelessTerminalItem.energy(upgraded));
        helper.assertTrue(upgraded.getHoverName().getString().equals("Poche"), "meme nom : " + upgraded.getHoverName().getString());

        // par un terminal pose (K7) : le meme objet en resultat
        Bench b = bench(helper, "piko_fab_sf_amelioration");
        grid(b, Map.of(0, terminal.copy(), 1, new ItemStack(Items.CRAFTING_TABLE), 2, new ItemStack(PikoItems.ADVANCED_CIRCUIT.get())));
        ItemStack shown = b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem();
        helper.assertTrue(ItemStack.matches(shown, upgraded), "le terminal pose montre le meme objet : " + shown);

        // un terminal de fabrication sans fil a la place du terminal sans fil : aucune recette
        cells.set(0, linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 1_234));
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, cells), level).isEmpty(),
                "un terminal de fabrication sans fil n'est pas un terminal sans fil");

        // comme les autres recettes d'etabli : un avancement la debloque (livre de recettes, doLimitedCrafting)
        helper.assertTrue(level.getServer().getAdvancements().get(Piko.id("recipes/tools/wireless_crafting_terminal")) != null,
                "l'avancement de la recette existe");

        IEnergyStorage energy = upgraded.getCapability(Capabilities.EnergyStorage.ITEM);
        helper.assertTrue(energy != null && energy.getMaxEnergyStored() == WirelessTerminalItem.CAPACITY,
                "la batterie du terminal sans fil : " + (energy == null ? null : energy.getMaxEnergyStored()));
        helper.succeed();
    }

    /**
     * L'infobulle d'un terminal sans fil, le simple et celui de fabrication : la ligne d'energie vient de {@code PikoTooltips}, qui l'ajoute a
     * tout objet Piko qui a la capacite d'energie. L'objet ne la redit pas (elle s'affichait deux fois) ; la liaison, elle, reste la sienne.
     */
    @GameTest(template = "empty5")
    public static void wirelessTerminalTooltipSaysTheEnergyOnlyOnce(GameTestHelper helper) {
        for (Item item : List.of(PikoItems.WIRELESS_TERMINAL.get(), PikoItems.WIRELESS_CRAFTING_TERMINAL.get())) {
            ItemStack stack = linked(helper, item, 1_234);
            helper.assertTrue(stack.getCapability(Capabilities.EnergyStorage.ITEM) != null,
                    "PikoTooltips ajoute la ligne d'energie aux objets Piko qui ont la capacite : " + item);
            List<Component> lines = new ArrayList<>();
            item.appendHoverText(stack, Item.TooltipContext.EMPTY, lines, TooltipFlag.NORMAL);
            helper.assertTrue(lines.stream().noneMatch(line -> line.getContents() instanceof TranslatableContents key && key.getKey().equals("gui.piko.energy")),
                    "l'objet ne dit pas son energie, PikoTooltips s'en charge : " + lines);
            helper.assertTrue(lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents key && key.getKey().equals("tooltip.piko.wireless.link")),
                    "la liaison est dite par l'objet : " + lines);
        }
        helper.succeed();
    }

    // --- I1 : l'emboitement sans fin (boite de Shulker, terminal sans fil, boite, terminal...) ---

    /** Une boite de Shulker pleine : ce que la grille tenue du terminal sans fil refuse. */
    private static ItemStack fullBox() {
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 5))));
        return box;
    }

    /** Un menu de terminal de fabrication sans fil tel que le client le construit : sans hote, sa grille n'est qu'une copie locale. */
    private static final class ClientLikeMenu extends CraftingTerminalMenu {
        ClientLikeMenu(Inventory inventory, BlockPos pos) {
            super(PikoMenus.WIRELESS_CRAFTING_TERMINAL.get(), 9, inventory, pos, InteractionHand.MAIN_HAND, null);
        }
    }

    /** Les boites de Shulker (pleine, ou d'une couleur) et un terminal de fabrication sans fil : ce que la grille tenue refuse. */
    private static List<ItemStack> refusedByTheHeldGrid(GameTestHelper helper) {
        return List.of(fullBox(), new ItemStack(Items.BLUE_SHULKER_BOX), linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 500));
    }

    /**
     * I1 : un objet que son mod dit non rangeable entre quand meme nu (le tiroir vide de Storage Drawers, que le mod refuse vide ou plein, et
     * que la recette du controleur demande), et reste refuse des qu'il porte quelque chose. Les boites de Shulker, vides comprises, et le
     * terminal de fabrication sans fil restent refuses quoi que l'objet reponde. Storage Drawers n'est pas dans les tests : la reponse de
     * l'objet est passee a la main, comme la donne {@code canFitInsideContainerItems}.
     */
    @GameTest(template = "empty5", timeoutTicks = 20)
    public static void wirelessGridAcceptsBareUnfitItems(GameTestHelper helper) {
        ItemStack bare = new ItemStack(Items.CHEST);
        ItemStack named = new ItemStack(Items.CHEST);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Tiroir"));
        ItemStack filled = new ItemStack(Items.CHEST);
        filled.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 5))));
        helper.assertTrue(WirelessCraftingTerminalItem.gridAccepts(bare, false), "un objet nu entre, meme dit non rangeable");
        helper.assertFalse(WirelessCraftingTerminalItem.gridAccepts(filled, false), "un objet non rangeable qui porte un contenu est refuse");
        helper.assertFalse(WirelessCraftingTerminalItem.gridAccepts(named, false), "un objet non rangeable qui porte un composant est refuse");
        helper.assertTrue(WirelessCraftingTerminalItem.gridAccepts(named, true) && WirelessCraftingTerminalItem.gridAccepts(filled, true),
                "un objet rangeable entre, charge ou non");
        for (ItemStack stack : List.of(new ItemStack(Items.SHULKER_BOX), new ItemStack(Items.BLUE_SHULKER_BOX), fullBox(),
                new ItemStack(PikoItems.WIRELESS_CRAFTING_TERMINAL.get()))) {
            for (boolean fits : new boolean[] {true, false}) {
                helper.assertFalse(WirelessCraftingTerminalItem.gridAccepts(stack, fits), "refuse quoi que l'objet reponde (" + fits + ") : " + stack);
            }
        }
        helper.succeed();
    }

    /**
     * I1 : la grille tenue du terminal sans fil refuse ce qui peut porter une grille ou un contenu a son tour : une boite de Shulker (pleine,
     * ou d'une couleur) et un terminal de fabrication sans fil. Un objet ordinaire entre, un coffre aussi, et le terminal sans fil simple (il
     * n'a pas de grille). Le refus tient a chaque chemin qui ecrit dans une case : la prediction du client (un menu sans hote), la case du
     * serveur, le gestionnaire de la grille, le clic gauche et le clic droit sur une case vide comme sur une case prise, la touche
     * numerique, et Maj + clic depuis l'inventaire (qui part au reseau, jamais dans la grille).
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void wirelessGridRefusesContainersAndTerminals(GameTestHelper helper) {
        WirelessBench w = wireless(helper, "piko_fab_sf_refus", InteractionHand.MAIN_HAND, 0);
        Inventory inventory = w.player().getInventory();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau en ligne")).thenExecute(() -> {
            ItemStack held = inventory.getItem(0);
            List<ItemStack> refused = refusedByTheHeldGrid(helper);
            List<ItemStack> accepted = List.of(new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.CHEST), linked(helper, PikoItems.WIRELESS_TERMINAL.get(), 500));

            // la prediction du client, qui n'a pas d'hote, et la case du serveur : le meme refus, sur les neuf cases
            CraftingTerminalMenu client = new ClientLikeMenu(inventory, helper.absolutePos(StorageGameTests.CONTROLLER));
            for (CraftingTerminalMenu menu : List.of(w.menu(), client)) {
                String side = menu == client ? "client" : "serveur";
                for (int i = 0; i < CraftingTerminalBlockEntity.SLOTS; i++) {
                    Slot slot = menu.getSlot(CraftingTerminalMenu.GRID_FIRST + i);
                    for (ItemStack stack : refused) {
                        helper.assertFalse(slot.mayPlace(stack), side + " : la case " + i + " refuse " + stack);
                    }
                    for (ItemStack stack : accepted) {
                        helper.assertTrue(slot.mayPlace(stack), side + " : la case " + i + " accepte " + stack);
                    }
                }
                // la meme question, posee par le gestionnaire de JEI (qui n'a que le menu)
                for (ItemStack stack : refused) {
                    helper.assertFalse(menu.gridAccepts(stack), side + " : la grille refuse " + stack);
                }
                for (ItemStack stack : accepted) {
                    helper.assertTrue(menu.gridAccepts(stack), side + " : la grille accepte " + stack);
                }
            }

            // le gestionnaire de la grille rend la pile entiere, en simulation comme pour de bon
            IItemHandler handler = ((SlotItemHandler) w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST)).getItemHandler();
            for (ItemStack stack : refused) {
                for (boolean simulate : new boolean[] {true, false}) {
                    helper.assertTrue(ItemStack.matches(handler.insertItem(0, stack.copy(), simulate), stack), "le gestionnaire refuse " + stack);
                }
            }
            helper.assertTrue(cell(w, 0).isEmpty() && !held.has(PikoDataComponents.CRAFTING_GRID.get()), "rien n'est entre : " + cell(w, 0));

            // clic gauche et clic droit, sur une case vide (4) puis sur une case prise par une planche (8) : le curseur garde sa pile
            w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST + 8).set(new ItemStack(Items.OAK_PLANKS));
            for (ItemStack stack : refused) {
                for (int button : new int[] {0, 1}) {
                    for (int index : new int[] {4, 8}) {
                        w.menu().setCarried(stack);
                        w.menu().clicked(CraftingTerminalMenu.GRID_FIRST + index, button, ClickType.PICKUP, w.player());
                        helper.assertTrue(w.menu().getCarried() == stack, "le curseur garde " + stack + " (bouton " + button + ", case " + index + ")");
                    }
                }
            }
            w.menu().setCarried(ItemStack.EMPTY);
            helper.assertTrue(cell(w, 4).isEmpty() && cell(w, 8).is(Items.OAK_PLANKS) && cell(w, 8).getCount() == 1,
                    "la grille n'a pas bouge : " + cell(w, 4) + " " + cell(w, 8));

            // la touche numerique : la case 1 de la barre porte la boite, la case 2 le terminal ; la case 0 est le terminal ouvert
            inventory.items.set(1, fullBox());
            inventory.items.set(2, linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 500));
            for (int hotbar : new int[] {1, 2}) {
                for (int index : new int[] {5, 8}) {
                    w.menu().clicked(CraftingTerminalMenu.GRID_FIRST + index, hotbar, ClickType.SWAP, w.player());
                }
            }
            helper.assertTrue(inventory.items.get(1).is(Items.SHULKER_BOX) && inventory.items.get(2).is(PikoItems.WIRELESS_CRAFTING_TERMINAL.get())
                    && cell(w, 5).isEmpty() && cell(w, 8).is(Items.OAK_PLANKS), "la touche numerique ne deplace rien");

            // Maj + clic sur la boite de l'inventaire : elle part au reseau, la grille reste telle quelle
            inventory.items.set(9, fullBox());
            w.menu().clicked(0, 0, ClickType.QUICK_MOVE, w.player());
            helper.assertTrue(inventory.items.get(9).isEmpty() && stock(helper, Items.SHULKER_BOX) == 1, "la boite est au reseau : " + stock(helper, Items.SHULKER_BOX));
            for (int i = 0; i < CraftingTerminalBlockEntity.SLOTS; i++) {
                helper.assertTrue(i == 8 ? cell(w, i).is(Items.OAK_PLANKS) : cell(w, i).isEmpty(), "la grille n'a pas bouge : case " + i + " " + cell(w, i));
            }
            helper.assertTrue(itemEntities(helper) == 0, "rien par terre");
        }).thenSucceed();
    }

    /**
     * Le terminal pose, lui, n'est pas concerne : il jette sa grille quand on le casse, il n'emboite rien. Sa case accepte la boite et le
     * terminal, au clic comme par le « + » de JEI.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void placedCraftingTerminalStillAcceptsContainers(GameTestHelper helper) {
        Bench b = bench(helper, "piko_fab_boite_posee");
        online(helper, b).thenExecute(() -> {
            for (ItemStack stack : refusedByTheHeldGrid(helper)) {
                helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.GRID_FIRST).mayPlace(stack) && b.menu().gridAccepts(stack), "la case du bloc accepte " + stack);
            }
            ItemStack box = fullBox();
            b.menu().setCarried(box.copy());
            click(b, CraftingTerminalMenu.GRID_FIRST + 3, 0, ClickType.PICKUP);
            helper.assertTrue(ItemStack.matches(cell(b, 3), box) && b.menu().getCarried().isEmpty(), "la boite entre dans la grille du bloc : " + cell(b, 3));
            live(helper).insert(new ItemStack(Items.SHULKER_BOX), false);
            fill(b, 1, List.of(alternatives(Items.SHULKER_BOX)));
            helper.assertTrue(cell(b, 0).is(Items.SHULKER_BOX) && stock(helper, Items.SHULKER_BOX) == 1, "le « + » pose la boite du reseau : " + cell(b, 0)
                    + ", reseau " + stock(helper, Items.SHULKER_BOX));
        }).thenSucceed();
    }

    /**
     * Le « + » de JEI saute une alternative refusee comme une alternative absente du reseau. Le reseau a une boite de Shulker, l'inventaire une
     * boite pleine et un terminal de fabrication sans fil, et un seul chene au reseau. Case 0 : [boite, boite pleine, chene] prend le chene ;
     * case 1 : [boite pleine] seule reste vide ; case 2 : [terminal] seul reste vide. Une alternative qu'un client forge (une boite) ne change
     * rien non plus. Les boites restent ou elles etaient, rien ne tombe, et la grille de l'objet ne porte que le chene.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void wirelessFillSkipsRefusedAlternatives(GameTestHelper helper) {
        WirelessBench w = wireless(helper, "piko_fab_sf_plus_refus", InteractionHand.MAIN_HAND, 0);
        Inventory inventory = w.player().getInventory();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau en ligne")).thenExecute(() -> {
            ItemStack held = inventory.getItem(0);
            live(helper).insert(new ItemStack(Items.SHULKER_BOX), false);
            live(helper).insert(new ItemStack(Items.OAK_PLANKS), false);
            inventory.items.set(9, fullBox());
            inventory.items.set(10, linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 500));
            List<ItemStack> planks = new ArrayList<>(List.of(new ItemStack(Items.SHULKER_BOX), fullBox(), new ItemStack(Items.OAK_PLANKS)));
            fill(w, 1, List.of(planks, List.of(fullBox()), List.of(linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 500))));
            helper.assertTrue(cell(w, 0).is(Items.OAK_PLANKS) && cell(w, 0).getCount() == 1, "case 0 : le chene, pas une boite : " + cell(w, 0));
            helper.assertTrue(cell(w, 1).isEmpty() && cell(w, 2).isEmpty(), "cases 1 et 2 : vides : " + cell(w, 1) + " " + cell(w, 2));
            helper.assertTrue(stock(helper, Items.SHULKER_BOX) == 1 && stock(helper, Items.OAK_PLANKS) == 0, "le reseau a toujours sa boite, et plus de chene");
            helper.assertTrue(inventory.items.get(9).is(Items.SHULKER_BOX) && inventory.items.get(10).is(PikoItems.WIRELESS_CRAFTING_TERMINAL.get()),
                    "la boite pleine et le terminal sont toujours dans l'inventaire");
            helper.assertTrue(itemEntities(helper) == 0, "rien par terre : " + itemEntities(helper));
            List<ItemStack> stored = storedGrid(held);
            helper.assertTrue(stored.getFirst().is(Items.OAK_PLANKS) && stored.stream().skip(1).allMatch(ItemStack::isEmpty), "l'objet ne porte que le chene : " + stored);

            // plusieurs jeux (Maj) : une boite ne se pose pas plus qu'avant
            live(helper).insert(new ItemStack(Items.OAK_PLANKS, 4), false);
            fill(w, 64, List.of(alternatives(Items.OAK_PLANKS), alternatives(Items.SHULKER_BOX)));
            helper.assertTrue(cell(w, 0).is(Items.OAK_PLANKS) && cell(w, 1).isEmpty(), "plusieurs jeux : la case 1 reste vide : " + cell(w, 1));
            helper.assertTrue(stock(helper, Items.SHULKER_BOX) == 1, "la boite du reseau n'a pas bouge");
        }).thenSucceed();
    }

    /** Un terminal de fabrication sans fil dont la grille porte une planche : il ne se range plus dans un conteneur. */
    private static ItemStack terminalWithAGrid(GameTestHelper helper) {
        ItemStack terminal = linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 500);
        terminal.set(PikoDataComponents.CRAFTING_GRID.get(), ItemContainerContents.fromItems(List.of(ItemStack.EMPTY, new ItemStack(Items.OAK_PLANKS))));
        return terminal;
    }

    /**
     * Le terminal de fabrication sans fil a grille vide reste rangeable : il entre dans une boite de Shulker (le bloc, par l'automatisation, et
     * la case du menu) et dans un sac, comme avant. Vide, c'est aussi une grille dont le composant est la mais dont les neuf cases sont vides
     * (une commande, une ancienne donnee) : le test porte sur le contenu, pas sur la presence du composant. La grille tenue refuse, elle,
     * la boite et le terminal.
     */
    @GameTest(template = "empty5")
    public static void wirelessCraftingTerminalWithAnEmptyGridStillFitsInContainers(GameTestHelper helper) {
        ItemStack plain = linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 500);
        ItemStack emptiedGrid = linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 500);
        emptiedGrid.set(PikoDataComponents.CRAFTING_GRID.get(), ItemContainerContents.fromItems(Collections.nCopies(9, ItemStack.EMPTY)));
        ShulkerBoxBlockEntity box = new ShulkerBoxBlockEntity(helper.absolutePos(new BlockPos(1, 1, 1)), Blocks.SHULKER_BOX.defaultBlockState());
        for (ItemStack terminal : List.of(plain, emptiedGrid)) {
            String what = terminal.has(PikoDataComponents.CRAFTING_GRID.get()) ? "grille vide gardee en composant" : "sans composant";
            helper.assertTrue(terminal.getItem().canFitInsideContainerItems() && terminal.canFitInsideContainerItems(), "il se range dans un conteneur (" + what + ")");
            helper.assertTrue(box.canPlaceItemThroughFace(0, terminal, null), "la boite de Shulker l'accepte (" + what + ")");
            helper.assertTrue(new ShulkerBoxSlot(new SimpleContainer(27), 0, 0, 0).mayPlace(terminal), "sa case dans le menu de la boite aussi (" + what + ")");
            helper.assertTrue(new BundleContents.Mutable(BundleContents.EMPTY).tryInsert(terminal.copy()) == 1, "le sac l'accepte (" + what + ")");
        }
        helper.assertFalse(box.canPlaceItemThroughFace(0, new ItemStack(Items.SHULKER_BOX), null), "une boite dans une boite : refusee, comme toujours");
        helper.succeed();
    }

    /**
     * Un terminal de fabrication sans fil dont la grille porte quelque chose ne se range ni dans une boite de Shulker ni dans un sac : c'est
     * ce qui coupe la chaine terminal, sac, terminal, sac... que la grille seule ne coupait pas (un sac vide entre dans la grille et recoit un
     * terminal sur place). Tous les chemins du vanilla le demandent a la pile : le bloc de la boite (automatisation), sa case, l'insertion
     * dans un sac, et les deux gestes du sac (le sac au curseur sur la case du terminal, le terminal au curseur sur la case du sac). Le
     * meme geste avec un terminal a grille vide, lui, range le terminal : la garde n'est pas un refus de tout.
     */
    @GameTest(template = "empty5")
    public static void wirelessTerminalWithAGridDoesNotFitInContainers(GameTestHelper helper) {
        ServerPlayer player = fakePlayer(helper, "piko_fab_sf_sac_refus", GameType.SURVIVAL);
        ItemStack full = terminalWithAGrid(helper);
        ItemStack empty = linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 500);
        helper.assertTrue(full.getItem().canFitInsideContainerItems(), "l'objet, lui, est toujours rangeable : c'est la pile qui dit non");
        helper.assertFalse(full.canFitInsideContainerItems(), "avec une grille non vide, la pile refuse");
        ShulkerBoxBlockEntity box = new ShulkerBoxBlockEntity(helper.absolutePos(new BlockPos(1, 1, 1)), Blocks.SHULKER_BOX.defaultBlockState());
        helper.assertFalse(box.canPlaceItemThroughFace(0, full, null), "la boite de Shulker le refuse (automatisation)");
        helper.assertFalse(new ShulkerBoxSlot(new SimpleContainer(27), 0, 0, 0).mayPlace(full), "sa case dans le menu de la boite aussi");
        helper.assertTrue(new BundleContents.Mutable(BundleContents.EMPTY).tryInsert(full.copy()) == 0, "le sac le refuse");

        // le terminal au curseur sur la case d'un sac (overrideOtherStackedOnMe)
        for (boolean fullGrid : new boolean[] {true, false}) {
            ItemStack bag = new ItemStack(Items.BUNDLE);
            ItemStack other = fullGrid ? full.copy() : empty.copy();
            Slot slotOfTheBag = new Slot(new SimpleContainer(bag), 0, 0, 0);
            helper.assertTrue(bag.overrideOtherStackedOnMe(other, slotOfTheBag, ClickAction.SECONDARY, player, SlotAccess.NULL), "le sac a repondu au clic droit");
            helper.assertTrue(bag.get(DataComponents.BUNDLE_CONTENTS).itemCopyStream().anyMatch(stack -> stack.is(PikoItems.WIRELESS_CRAFTING_TERMINAL.get())) == !fullGrid,
                    "le terminal " + (fullGrid ? "a grille pleine ne rentre pas" : "a grille vide rentre") + " dans le sac : " + bag.get(DataComponents.BUNDLE_CONTENTS));
        }
        // le sac au curseur sur la case d'un terminal (overrideStackedOnOther)
        for (boolean fullGrid : new boolean[] {true, false}) {
            ItemStack bag = new ItemStack(Items.BUNDLE);
            ItemStack terminal = fullGrid ? full.copy() : empty.copy();
            Slot slotOfTheTerminal = new Slot(new SimpleContainer(terminal), 0, 0, 0);
            helper.assertTrue(bag.overrideStackedOnOther(slotOfTheTerminal, ClickAction.SECONDARY, player), "le sac a repondu au clic droit");
            boolean taken = bag.get(DataComponents.BUNDLE_CONTENTS).itemCopyStream().anyMatch(stack -> stack.is(PikoItems.WIRELESS_CRAFTING_TERMINAL.get()));
            helper.assertTrue(taken == !fullGrid && slotOfTheTerminal.hasItem() == fullGrid, "le sac " + (fullGrid ? "ne prend pas le terminal a grille pleine" : "prend le terminal a grille vide")
                    + " : " + bag.get(DataComponents.BUNDLE_CONTENTS));
        }
        helper.succeed();
    }

    /**
     * La chaine terminal, sac, terminal, sac... ne s'allonge plus. Dans la grille tenue du terminal sans fil, un sac vide (la grille l'accepte :
     * il peut entrer dans un conteneur) ne recoit plus un terminal qui porte lui-meme quelque chose, par le clic droit du vanilla : le terminal
     * reste au curseur, le sac reste vide, l'objet porte toujours son sac vide. Un terminal a grille vide, lui, entre dans le sac : la chaine
     * s'arrete la, car ce terminal ne peut rien porter tant qu'il est dans le sac.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void wirelessTerminalWithAGridCannotBeSackedInTheHeldGrid(GameTestHelper helper) {
        WirelessBench w = wireless(helper, "piko_fab_sf_sac_chaine", InteractionHand.MAIN_HAND, 0);
        Inventory inventory = w.player().getInventory();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau en ligne")).thenExecute(() -> {
            ItemStack held = inventory.getItem(0);
            ItemStack emptyBag = new ItemStack(Items.BUNDLE);
            helper.assertTrue(w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST).mayPlace(emptyBag), "le sac vide entre dans la grille");
            w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST).set(emptyBag);

            // un terminal qui porte un sac : le sac de la grille le refuse
            ItemStack inner = linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 500);
            inner.set(PikoDataComponents.CRAFTING_GRID.get(), ItemContainerContents.fromItems(List.of(new ItemStack(Items.BUNDLE))));
            w.menu().setCarried(inner);
            w.menu().clicked(CraftingTerminalMenu.GRID_FIRST, 1, ClickType.PICKUP, w.player());
            helper.assertTrue(w.menu().getCarried() == inner, "le terminal a grille pleine reste au curseur : " + w.menu().getCarried());
            helper.assertTrue(cell(w, 0).get(DataComponents.BUNDLE_CONTENTS).isEmpty(), "le sac de la grille reste vide : " + cell(w, 0).get(DataComponents.BUNDLE_CONTENTS));
            helper.assertTrue(storedGrid(held).getFirst().is(Items.BUNDLE) && storedGrid(held).getFirst().get(DataComponents.BUNDLE_CONTENTS).isEmpty(),
                    "l'objet porte son sac vide : " + storedGrid(held).getFirst());

            // un terminal a grille vide entre : un seul niveau, il ne peut plus rien porter dans le sac
            ItemStack plain = linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 500);
            w.menu().setCarried(plain);
            w.menu().clicked(CraftingTerminalMenu.GRID_FIRST, 1, ClickType.PICKUP, w.player());
            helper.assertTrue(w.menu().getCarried().isEmpty(), "le terminal a grille vide est rentre dans le sac : " + w.menu().getCarried());
            helper.assertTrue(cell(w, 0).get(DataComponents.BUNDLE_CONTENTS).itemCopyStream().anyMatch(stack -> stack.is(PikoItems.WIRELESS_CRAFTING_TERMINAL.get())),
                    "et le sac le porte : " + cell(w, 0).get(DataComponents.BUNDLE_CONTENTS));
        }).thenSucceed();
    }

    /**
     * Une grille tenue deja chargee d'une boite de Shulker (une donnee d'avant la regle, ou une commande) s'ouvre sans planter : les boites
     * sont dans leurs cases, l'apercu se calcule. Le joueur peut les en sortir, au clic (au curseur) et par Maj + clic (dans l'inventaire) ;
     * la grille de l'objet suit, sans rien doubler ni perdre ; une fois sorties, elles n'y rentrent plus. Le menu ferme rend le curseur au
     * joueur : deux boites en tout.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void wirelessGridWithALegacyBoxOpensAndGivesItBack(GameTestHelper helper) {
        WirelessBench w = wireless(helper, "piko_fab_sf_ancienne_boite", InteractionHand.MAIN_HAND, 0);
        Inventory inventory = w.player().getInventory();
        BlockPos controller = helper.absolutePos(StorageGameTests.CONTROLLER);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau en ligne")).thenExecute(() -> {
            ItemStack held = inventory.getItem(0);
            ItemStack first = fullBox();
            ItemStack second = fullBox();
            held.set(PikoDataComponents.CRAFTING_GRID.get(), ItemContainerContents.fromItems(
                    List.of(ItemStack.EMPTY, ItemStack.EMPTY, first, second, ItemStack.EMPTY, new ItemStack(Items.OAK_PLANKS))));
            w.menu().removed(w.player());
            WirelessCraftingTerminalMenu legacy = new WirelessCraftingTerminalMenu(8, inventory, controller, InteractionHand.MAIN_HAND);
            w.player().containerMenu = legacy;
            legacy.broadcastChanges();
            helper.assertTrue(legacy.stillValid(w.player()), "le menu s'ouvre");
            helper.assertTrue(ItemStack.matches(legacy.getSlot(CraftingTerminalMenu.GRID_FIRST + 2).getItem(), first)
                    && ItemStack.matches(legacy.getSlot(CraftingTerminalMenu.GRID_FIRST + 3).getItem(), second), "les deux boites sont dans leurs cases");

            // au curseur
            legacy.clicked(CraftingTerminalMenu.GRID_FIRST + 2, 0, ClickType.PICKUP, w.player());
            helper.assertTrue(ItemStack.matches(legacy.getCarried(), first), "la boite est au curseur : " + legacy.getCarried());
            helper.assertTrue(storedGrid(held).get(2).isEmpty() && ItemStack.matches(storedGrid(held).get(3), second), "l'objet a perdu la boite sortie : " + storedGrid(held));
            // elle n'y rentre plus
            legacy.clicked(CraftingTerminalMenu.GRID_FIRST + 2, 0, ClickType.PICKUP, w.player());
            helper.assertTrue(ItemStack.matches(legacy.getCarried(), first) && legacy.getSlot(CraftingTerminalMenu.GRID_FIRST + 2).getItem().isEmpty(),
                    "la boite ne retourne pas dans la grille");
            // Maj + clic : l'autre boite part dans l'inventaire
            legacy.clicked(CraftingTerminalMenu.GRID_FIRST + 3, 0, ClickType.QUICK_MOVE, w.player());
            helper.assertTrue(countIn(inventory, Items.SHULKER_BOX) == 1 && storedGrid(held).get(3).isEmpty(), "l'autre boite est dans l'inventaire : "
                    + countIn(inventory, Items.SHULKER_BOX));
            List<ItemStack> stored = storedGrid(held);
            helper.assertTrue(stored.get(5).is(Items.OAK_PLANKS) && stored.stream().filter(stack -> !stack.isEmpty()).count() == 1, "la planche est restee : " + stored);
            helper.assertTrue(stock(helper, Items.SHULKER_BOX) == 0 && itemEntities(helper) == 0, "ni au reseau ni par terre");

            // le menu ferme : le curseur revient au joueur, deux boites en tout
            legacy.removed(w.player());
            helper.assertTrue(countIn(inventory, Items.SHULKER_BOX) == 2 && itemEntities(helper) == 0, "deux boites en tout : " + countIn(inventory, Items.SHULKER_BOX));
        }).thenSucceed();
    }

    /**
     * La recharge de la boucle ne remet que ce que la grille accepte. Une grille d'avant la regle porte une boite de Shulker et un colorant
     * bleu ; le reseau a une autre boite et du colorant. Un clic fabrique la boite bleue : la case de la boite, videe, ne reprend pas celle du
     * reseau ; la case du colorant reprend le sien.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void wirelessCraftingLoopNeverRefillsARefusedStack(GameTestHelper helper) {
        WirelessBench w = wireless(helper, "piko_fab_sf_recharge_refus", InteractionHand.MAIN_HAND, 0);
        Inventory inventory = w.player().getInventory();
        BlockPos controller = helper.absolutePos(StorageGameTests.CONTROLLER);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau en ligne")).thenExecute(() -> {
            ItemStack held = inventory.getItem(0);
            held.set(PikoDataComponents.CRAFTING_GRID.get(), ItemContainerContents.fromItems(List.of(new ItemStack(Items.SHULKER_BOX), new ItemStack(Items.BLUE_DYE))));
            live(helper).insert(new ItemStack(Items.SHULKER_BOX), false);
            live(helper).insert(new ItemStack(Items.BLUE_DYE, 3), false);
            w.menu().removed(w.player());
            WirelessCraftingTerminalMenu legacy = new WirelessCraftingTerminalMenu(8, inventory, controller, InteractionHand.MAIN_HAND);
            w.player().containerMenu = legacy;
            legacy.broadcastChanges();
            helper.assertTrue(legacy.getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().is(Items.BLUE_SHULKER_BOX), "l'apercu : la boite bleue : "
                    + legacy.getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem());

            legacy.clicked(CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP, w.player());
            helper.assertTrue(legacy.getCarried().is(Items.BLUE_SHULKER_BOX), "la boite bleue est au curseur : " + legacy.getCarried());
            helper.assertTrue(legacy.getSlot(CraftingTerminalMenu.GRID_FIRST).getItem().isEmpty(),
                    "la case de la boite ne reprend pas celle du reseau : " + legacy.getSlot(CraftingTerminalMenu.GRID_FIRST).getItem());
            helper.assertTrue(legacy.getSlot(CraftingTerminalMenu.GRID_FIRST + 1).getItem().is(Items.BLUE_DYE) && legacy.getSlot(CraftingTerminalMenu.GRID_FIRST + 1).getItem().getCount() == 1,
                    "la case du colorant reprend le sien : " + legacy.getSlot(CraftingTerminalMenu.GRID_FIRST + 1).getItem());
            helper.assertTrue(stock(helper, Items.SHULKER_BOX) == 1 && stock(helper, Items.BLUE_DYE) == 2,
                    "le reseau a sa boite, et 2 colorants : " + stock(helper, Items.SHULKER_BOX) + " " + stock(helper, Items.BLUE_DYE));
            helper.assertTrue(storedGrid(held).get(0).isEmpty() && storedGrid(held).get(1).is(Items.BLUE_DYE), "l'objet porte la meme grille : " + storedGrid(held));
        }).thenSucceed();
    }

    /**
     * Un reste de recette que la grille refuse ne va jamais dans la grille : dans l'inventaire du joueur, et, quand il est plein et que le
     * reseau n'a plus de place, par terre. Une recette ajoutee pour un instant rend une boite de Shulker pleine en reste d'un diamant fabrique ;
     * rien n'est perdu ni double (la grille de l'objet n'a pas de boite), et les recettes sont remises dans la meme foulee.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void wirelessRemainderThatTheGridRefusesGoesToTheInventory(GameTestHelper helper) {
        WirelessBench w = wireless(helper, "piko_fab_sf_reste_refus", InteractionHand.MAIN_HAND, 0);
        Inventory inventory = w.player().getInventory();
        RecipeManager recipes = helper.getLevel().getRecipeManager();
        List<RecipeHolder<?>> original = new ArrayList<>(recipes.getRecipes());
        ItemStack rest = fullBox();
        RecipeHolder<ShapelessRecipe> leavesABox = new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(Piko.MOD_ID, "test_reste_boite"),
                new ShapelessRecipe("", CraftingBookCategory.MISC, new ItemStack(Items.DIAMOND),
                        NonNullList.of(Ingredient.EMPTY, Ingredient.of(Items.GOLD_NUGGET), Ingredient.of(Items.OAK_PLANKS))) {
                    @Override
                    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
                        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
                        remaining.set(0, rest.copy());
                        return remaining;
                    }
                });
        List<ItemStack> disks = new ArrayList<>();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau en ligne")).thenExecute(() -> {
            try {
                List<RecipeHolder<?>> both = new ArrayList<>(original);
                both.addFirst(leavesABox);
                recipes.replaceRecipes(both);
                for (int i = 0; i < 2; i++) {
                    w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST).set(new ItemStack(Items.GOLD_NUGGET));
                    w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST + 1).set(new ItemStack(Items.OAK_PLANKS));
                    if (i == 1) {
                        fillInventory(w.player());
                        disks.addAll(removeDisks(helper));
                    }
                    w.menu().clicked(CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.PICKUP, w.player());
                    helper.assertTrue(w.menu().getCarried().is(Items.DIAMOND) && w.menu().getCarried().getCount() == i + 1, "le diamant " + (i + 1) + " est au curseur : "
                            + w.menu().getCarried());
                    for (int cell = 0; cell < CraftingTerminalBlockEntity.SLOTS; cell++) {
                        helper.assertTrue(cell(w, cell).isEmpty(), "aucune boite dans la grille : case " + cell + " " + cell(w, cell));
                    }
                    if (i == 0) {
                        helper.assertTrue(countIn(inventory, Items.SHULKER_BOX) == 1 && onTheGround(helper, Items.SHULKER_BOX) == 0,
                                "le reste est dans l'inventaire : " + countIn(inventory, Items.SHULKER_BOX));
                    }
                }
                helper.assertTrue(countIn(inventory, Items.SHULKER_BOX) == 1 && onTheGround(helper, Items.SHULKER_BOX) == 1,
                        "inventaire plein et reseau sans place : le second reste est par terre : " + onTheGround(helper, Items.SHULKER_BOX));
                helper.assertTrue(stock(helper, Items.SHULKER_BOX) == 0, "rien au reseau");
            } finally {
                recipes.replaceRecipes(original);
                if (!disks.isEmpty()) {
                    putDisksBack(helper, disks);
                }
            }
        }).thenSucceed();
    }

    /**
     * Le terminal sans fil garde aussi le cristal qui se rend intact (le cristal d'infusion maitre) : Maj + clic fabrique les 16 jeux, le
     * cristal reste dans sa case et sur l'objet tenu, jamais dans l'inventaire. Un reste qui s'empile (3 etoiles du Nether) retourne sur sa
     * pile, comme a l'etabli vanilla : la case en garde 3.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void wirelessMasterCrystalStaysInItsCell(GameTestHelper helper) {
        WirelessBench w = wireless(helper, "piko_fab_sf_cristal", InteractionHand.MAIN_HAND, 0);
        Inventory inventory = w.player().getInventory();
        RecipeManager recipes = helper.getLevel().getRecipeManager();
        List<RecipeHolder<?>> original = new ArrayList<>(recipes.getRecipes());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau en ligne")).thenExecute(() -> {
            try {
                List<RecipeHolder<?>> both = new ArrayList<>(original);
                both.add(crystalRecipe());
                recipes.replaceRecipes(both);
                ItemStack held = inventory.getItem(0);
                crystalGrid(new ItemStack(Items.TOTEM_OF_UNDYING), 16).forEach((cell, stack) -> w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST + cell).set(stack));
                w.menu().clicked(CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE, w.player());
                helper.assertTrue(countIn(inventory, Items.DIAMOND) == 16, "16 diamants d'un coup : " + countIn(inventory, Items.DIAMOND));
                helper.assertTrue(cell(w, 4).is(Items.TOTEM_OF_UNDYING) && cell(w, 4).getCount() == 1, "le cristal reste dans sa case : " + cell(w, 4));
                helper.assertTrue(ItemStack.matches(storedGrid(held).get(4), cell(w, 4)), "et sur l'objet tenu : " + storedGrid(held).get(4));
                helper.assertTrue(countIn(inventory, Items.TOTEM_OF_UNDYING) == 0, "pas de cristal dans l'inventaire");

                crystalGrid(new ItemStack(Items.NETHER_STAR, 3), 2).forEach((cell, stack) -> w.menu().getSlot(CraftingTerminalMenu.GRID_FIRST + cell).set(stack));
                w.menu().clicked(CraftingTerminalMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE, w.player());
                helper.assertTrue(countIn(inventory, Items.DIAMOND) == 18, "2 diamants de plus : " + countIn(inventory, Items.DIAMOND));
                helper.assertTrue(cell(w, 4).is(Items.NETHER_STAR) && cell(w, 4).getCount() == 3, "chaque etoile revient sur sa pile : " + cell(w, 4));
                helper.assertTrue(countIn(inventory, Items.NETHER_STAR) == 0 && stock(helper, Items.NETHER_STAR) == 0 && onTheGround(helper, Items.NETHER_STAR) == 0,
                        "aucune etoile hors de la grille");
            } finally {
                recipes.replaceRecipes(original);
            }
        }).thenSucceed();
    }
}
