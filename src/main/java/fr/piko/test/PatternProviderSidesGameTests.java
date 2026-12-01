package fr.piko.test;

import static fr.piko.test.AutocraftGameTests.fakePlayer;
import static fr.piko.test.AutocraftGameTests.key;
import static fr.piko.test.AutocraftMachineGameTests.entry;
import static fr.piko.test.AutocraftMachineGameTests.processingStack;

import fr.piko.Piko;
import fr.piko.block.PushSides;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineMenu;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.storage.HolderSettings;
import fr.piko.storage.PatternProviderBlock;
import fr.piko.storage.PatternProviderBlockEntity;
import fr.piko.storage.ProcessingPattern;
import fr.piko.storage.StorageNetwork;
import fr.piko.api.storage.StoredItem;
import fr.piko.storage.TransferBlock;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.PatternHolder.Readiness;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Le fournisseur de motifs sans orientation : pose n'importe comment, il pousse vers toutes ses faces ; la cle et l'ecran le fixent sur une
 * seule ; un fournisseur d'un monde d'avant passe a toutes les faces seulement si cela ne change rien. Et ses pages de motifs, que les
 * ameliorations de capacite ouvrent.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class PatternProviderSidesGameTests {
    /** Le fournisseur, au milieu de la zone : ses six voisins y sont aussi. */
    private static final BlockPos CENTER = new BlockPos(2, 2, 2);

    /** Minerai de fer -> 2 fers bruts. */
    private static ProcessingPattern ore() {
        return new ProcessingPattern(List.of(entry(Items.IRON_ORE, 1)), List.of(entry(Items.RAW_IRON, 2)));
    }

    /** Pose un fournisseur sur toutes les faces, sa plaque vers {@code facing}, avec le motif du minerai. */
    private static PatternProviderBlockEntity allSides(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, PikoBlocks.PATTERN_PROVIDER.get().defaultBlockState().setValue(TransferBlock.FACING, facing)
                .setValue(PatternProviderBlock.ALL_SIDES, true));
        PatternProviderBlockEntity provider = helper.getBlockEntity(pos);
        provider.guiItems().setStackInSlot(0, processingStack(ore()));
        return provider;
    }

    private static ChestBlockEntity chest(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Blocks.CHEST);
        return helper.getBlockEntity(pos);
    }

    private static int count(ChestBlockEntity chest, Item item) {
        return chest.countItem(item);
    }

    /** Le fournisseur pose par un joueur qui clique la face {@code clicked} d'un bloc, en regardant vers {@code yaw}. */
    private static BlockState placed(GameTestHelper helper, ServerPlayer player, Direction clicked, float yaw) {
        player.setYRot(yaw);
        BlockPos at = helper.absolutePos(CENTER);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), clicked, at.relative(clicked.getOpposite()), false);
        return PikoBlocks.PATTERN_PROVIDER.get().getStateForPlacement(
                new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, new ItemStack(PikoItems.PATTERN_PROVIDER.get()), hit));
    }

    /** Un coup de cle sur la face {@code face} du bloc en {@code pos}. */
    static void wrench(GameTestHelper helper, ServerPlayer player, BlockPos pos, Direction face) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.WRENCH.get()));
        BlockPos at = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at).relative(face, 0.5), face, at, false);
        PikoItems.WRENCH.get().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    /**
     * Pose dans tous les sens (six faces cliquees, quatre regards) : toujours toutes les faces, le modele debout ; et une machine sur
     * n'importe laquelle des six faces recoit les entrees.
     */
    @GameTest(template = "empty5")
    public static void providerPlacedAnyWayFeedsEveryFace(GameTestHelper helper) {
        ServerPlayer player = fakePlayer(helper, "piko_provider_place", GameType.SURVIVAL);
        ProcessingPattern ore = ore();
        for (Direction clicked : Direction.values()) {
            for (float yaw : new float[] {0, 90, 180, 270}) {
                BlockState state = placed(helper, player, clicked, yaw);
                helper.assertTrue(state.getValue(PatternProviderBlock.ALL_SIDES), "pose sur " + clicked + " : toutes les faces");
                helper.assertTrue(state.getValue(TransferBlock.FACING).getAxis().isHorizontal(), "le modele reste debout : " + state);
                helper.assertTrue(PatternProviderBlock.pushSide(state) == null, "il ne pousse pas par une seule face");
            }
            helper.setBlock(CENTER, placed(helper, player, clicked, 0));
            PatternProviderBlockEntity provider = helper.getBlockEntity(CENTER);
            provider.guiItems().setStackInSlot(0, processingStack(ore));
            helper.assertTrue(provider.readiness(ore) == Readiness.NO_MACHINE, "rien autour : pas de machine");
            for (Direction side : Direction.values()) {
                BlockPos at = CENTER.relative(side);
                ChestBlockEntity machine = chest(helper, at);
                helper.assertTrue(provider.run(ore).isEmpty(), "pose sur " + clicked + ", la machine " + side + " prend tout");
                helper.assertTrue(count(machine, Items.IRON_ORE) == 1, "pose sur " + clicked + ", la machine " + side + " a son minerai");
                machine.clearContent();
                helper.setBlock(at, Blocks.AIR);
            }
            provider.guiItems().setStackInSlot(0, ItemStack.EMPTY);
            helper.setBlock(CENTER, Blocks.AIR);
        }
        helper.succeed();
    }

    /** Plusieurs voisins : chacun son tour, dans l'ordre des faces (bas, haut, nord, sud, ouest, est). */
    @GameTest(template = "empty5")
    public static void providerTakesTurnsAmongItsNeighbours(GameTestHelper helper) {
        PatternProviderBlockEntity provider = allSides(helper, CENTER, Direction.NORTH);
        ChestBlockEntity up = chest(helper, CENTER.above());
        ChestBlockEntity south = chest(helper, CENTER.south());
        ChestBlockEntity east = chest(helper, CENTER.east());
        for (int i = 0; i < 4; i++) {
            helper.assertTrue(provider.run(ore()).isEmpty(), "envoi " + i);
        }
        helper.assertTrue(count(up, Items.IRON_ORE) == 2 && count(south, Items.IRON_ORE) == 1 && count(east, Items.IRON_ORE) == 1,
                "haut, sud, est, puis haut : " + count(up, Items.IRON_ORE) + " " + count(south, Items.IRON_ORE) + " " + count(east, Items.IRON_ORE));
        helper.succeed();
    }

    /**
     * Mode bloquant, comme dans AE2 : chaque voisin compte a part. Celui qui garde une entree est saute, le suivant la recoit ; quand tous en
     * gardent, le fournisseur refuse ; sans le mode bloquant, il envoie quand meme.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void blockingSkipsOnlyTheBusyNeighbour(GameTestHelper helper) {
        PatternProviderBlockEntity provider = allSides(helper, CENTER, Direction.NORTH);
        provider.setBlocking(true);
        ChestBlockEntity up = chest(helper, CENTER.above());
        ChestBlockEntity south = chest(helper, CENTER.south());
        up.setItem(0, new ItemStack(Items.IRON_ORE));
        ProcessingPattern ore = ore();
        helper.startSequence().thenExecute(() -> {
            helper.assertTrue(provider.readiness(ore) == Readiness.READY, "le sud est libre");
            helper.assertTrue(provider.run(ore).isEmpty(), "envoye");
            helper.assertTrue(count(up, Items.IRON_ORE) == 1 && count(south, Items.IRON_ORE) == 1, "le haut, occupe, est saute : le sud recoit");
        }).thenExecuteAfter(1, () -> {
            helper.assertTrue(provider.readiness(ore) == Readiness.REFUSED, "les deux gardent une entree : refuse");
            provider.setBlocking(false);
            helper.assertTrue(provider.readiness(ore) == Readiness.READY, "sans le mode bloquant, il envoie quand meme");
        }).thenSucceed();
    }

    /**
     * Sur toutes les faces, un tuyau Piko et un coffre relie au reseau par une interface d'inventaire ne sont pas des machines : le fournisseur
     * ne les remplit pas. Fixe sur la face du coffre, il le sert, comme avant.
     */
    @GameTest(template = "empty5")
    public static void allSidesSkipsPipesAndLinkedStorage(GameTestHelper helper) {
        PatternProviderBlockEntity provider = allSides(helper, CENTER, Direction.NORTH);
        helper.setBlock(CENTER.above(), PikoBlocks.COPPER_ITEM_PIPE.get());
        ChestBlockEntity linked = chest(helper, CENTER.north());
        helper.setBlock(CENTER.north().north(), PikoBlocks.INVENTORY_INTERFACE.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.SOUTH));
        ProcessingPattern ore = ore();
        helper.assertTrue(provider.readiness(ore) == Readiness.NO_MACHINE, "ni le tuyau ni le coffre relie ne sont des machines");
        ChestBlockEntity machine = chest(helper, CENTER.below());
        helper.assertTrue(provider.run(ore).isEmpty() && count(machine, Items.IRON_ORE) == 1, "la machine du dessous recoit");
        helper.assertTrue(count(linked, Items.IRON_ORE) == 0, "le coffre relie ne recoit rien");
        provider.setPushSide(Direction.NORTH, Direction.NORTH);
        helper.assertTrue(provider.run(ore).isEmpty() && count(linked, Items.IRON_ORE) == 1, "fixe sur sa face, il sert le coffre, comme avant");
        helper.succeed();
    }

    /**
     * La cle, comme dans AE2 : sur toutes les faces, un coup sur une face fixe la face d'en face ; un coup sur la face opposee a celle fixee la
     * retourne ; un coup sur la face fixee revient a toutes. Fixe, il ne sert plus que cette face. Le bouton de l'ecran fait le tour des faces.
     */
    @GameTest(template = "empty5")
    public static void wrenchFixesOneFace(GameTestHelper helper) {
        ServerPlayer player = fakePlayer(helper, "piko_provider_wrench", GameType.SURVIVAL);
        PatternProviderBlockEntity provider = allSides(helper, CENTER, Direction.NORTH);
        ChestBlockEntity north = chest(helper, CENTER.north());
        ChestBlockEntity south = chest(helper, CENTER.south());
        ProcessingPattern ore = ore();

        wrench(helper, player, CENTER, Direction.NORTH);
        helper.assertTrue(provider.pushSide() == Direction.SOUTH, "un coup au nord : il pousse au sud : " + provider.pushSide());
        helper.assertFalse(helper.getBlockState(CENTER).getValue(PatternProviderBlock.ALL_SIDES), "plus sur toutes les faces");
        helper.assertTrue(helper.getBlockState(CENTER).getValue(TransferBlock.FACING) == Direction.SOUTH, "la plaque passe au sud");
        provider.run(ore);
        provider.run(ore);
        helper.assertTrue(count(south, Items.IRON_ORE) == 2 && count(north, Items.IRON_ORE) == 0, "seul le sud recoit");

        wrench(helper, player, CENTER, Direction.NORTH);
        helper.assertTrue(provider.pushSide() == Direction.NORTH, "encore au nord : il se retourne : " + provider.pushSide());
        provider.run(ore);
        helper.assertTrue(count(north, Items.IRON_ORE) == 1 && count(south, Items.IRON_ORE) == 2, "seul le nord recoit");

        wrench(helper, player, CENTER, Direction.NORTH);
        helper.assertTrue(provider.pushSide() == null && helper.getBlockState(CENTER).getValue(PatternProviderBlock.ALL_SIDES),
                "sur la face fixee : toutes les faces");

        wrench(helper, player, CENTER, Direction.UP);
        helper.assertTrue(provider.pushSide() == Direction.DOWN, "un coup en haut : il pousse en bas : " + provider.pushSide());
        wrench(helper, player, CENTER, Direction.DOWN);
        helper.assertTrue(provider.pushSide() == null, "sur la face fixee : toutes");
        helper.assertTrue(helper.getBlockState(CENTER).getValue(TransferBlock.FACING).getAxis().isHorizontal(), "le modele se redresse");

        MachineMenu menu = new MachineMenu(1, player.getInventory(), provider);
        Direction[] cycle = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null};
        for (Direction expected : cycle) {
            helper.assertTrue(menu.clickMenuButton(player, HolderSettings.CYCLE_PUSH_SIDE), "le bouton de la face repond");
            helper.assertTrue(provider.pushSide() == expected, "le bouton passe a " + expected + " : " + provider.pushSide());
            helper.assertTrue(provider.guiValue(GuiValue.PUSH_SIDE) == PushSides.id(expected), "l'ecran le lit");
        }
        helper.assertTrue(PushSides.byId(0) == null && PushSides.byId(PushSides.id(Direction.WEST)) == Direction.WEST, "aller-retour des numeros");
        helper.succeed();
    }

    /**
     * Un fournisseur d'un monde d'avant (sans all_sides dans son etat, sans sides_checked dans son entite) : l'etat se lit fixe sur sa plaque.
     * Au premier tick, il passe a toutes les faces si cela ne change rien a ce qu'il sert (A : sa machine devant la plaque, rien d'autre ; D :
     * rien autour). Sinon il garde sa face : B a une seconde machine a cote ; la plaque de C ne touche rien, mais un coffre de rangement est
     * a cote, qu'il ne doit pas se mettre a remplir.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void oldProvidersSwitchOnlyWhenNothingChanges(GameTestHelper helper) {
        CompoundTag oldState = new CompoundTag();
        oldState.putString("Name", "piko:pattern_provider");
        CompoundTag properties = new CompoundTag();
        properties.putString("facing", "east");
        oldState.put("Properties", properties);
        BlockState read = NbtUtils.readBlockState(helper.getLevel().holderLookup(Registries.BLOCK), oldState);
        helper.assertTrue(read.is(PikoBlocks.PATTERN_PROVIDER.get()) && !read.getValue(PatternProviderBlock.ALL_SIDES)
                && read.getValue(TransferBlock.FACING) == Direction.EAST, "l'etat d'avant se lit fixe sur sa plaque : " + read);

        BlockPos a = new BlockPos(1, 1, 1);
        BlockPos b = new BlockPos(1, 3, 3);
        BlockPos c = new BlockPos(3, 1, 3);
        BlockPos d = new BlockPos(3, 3, 1);
        PatternProviderBlockEntity providerA = old(helper, a, Direction.EAST);
        ChestBlockEntity machineA = chest(helper, a.east());
        PatternProviderBlockEntity providerB = old(helper, b, Direction.EAST);
        chest(helper, b.east());
        chest(helper, b.north());
        PatternProviderBlockEntity providerC = old(helper, c, Direction.NORTH);
        ChestBlockEntity storageC = chest(helper, c.east());
        old(helper, d, Direction.SOUTH);
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(helper.getBlockState(a).getValue(PatternProviderBlock.ALL_SIDES), "A passe a toutes les faces");
            helper.assertTrue(helper.getBlockState(d).getValue(PatternProviderBlock.ALL_SIDES), "D, sans rien autour, aussi");
        }).thenExecute(() -> {
            helper.assertTrue(helper.getBlockState(a).getValue(TransferBlock.FACING) == Direction.EAST, "A garde sa plaque ou elle est");
            helper.assertTrue(providerB.pushSide() == Direction.EAST, "B garde sa face : une seconde machine le toucherait");
            helper.assertTrue(providerC.pushSide() == Direction.NORTH, "C garde sa face : il remplirait le coffre d'a cote");
            helper.assertTrue(providerC.readiness(ore()) == Readiness.NO_MACHINE && count(storageC, Items.IRON_ORE) == 0, "C ne sert rien, comme avant");
            helper.assertTrue(providerA.run(ore()).isEmpty() && count(machineA, Items.IRON_ORE) == 1, "A sert toujours sa machine");
            CompoundTag saved = providerA.saveWithoutMetadata(helper.getLevel().registryAccess());
            helper.assertTrue(saved.getBoolean("sides_checked"), "la verification est notee : elle ne se refait pas");
        }).thenSucceed();
    }

    /** Un fournisseur fixe sur {@code facing}, relu comme une entite d'un monde d'avant (sans sides_checked). */
    private static PatternProviderBlockEntity old(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, PikoBlocks.PATTERN_PROVIDER.get().defaultBlockState().setValue(TransferBlock.FACING, facing));
        PatternProviderBlockEntity provider = helper.getBlockEntity(pos);
        provider.guiItems().setStackInSlot(0, processingStack(ore()));
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = provider.saveWithoutMetadata(registries);
        tag.remove("sides_checked");
        provider.loadWithComponents(tag, registries);
        return provider;
    }

    /**
     * Sur toutes les faces, il ne tire les produits que des machines qu'il a servies : un coffre voisin ou il n'a rien envoye garde son fer.
     * Le bloc servi casse, la face est oubliee : un coffre pose a sa place n'est pas vide non plus.
     */
    @GameTest(template = "empty5")
    public static void allSidesPullsOnlyFromFedMachines(GameTestHelper helper) {
        PatternProviderBlockEntity provider = allSides(helper, CENTER, Direction.NORTH);
        ChestBlockEntity stock = chest(helper, CENTER.east());
        stock.setItem(0, new ItemStack(Items.RAW_IRON, 2));
        ChestBlockEntity machine = chest(helper, CENTER.north());
        // seul le nord prend le minerai : l'est est plein de fer d'un bout a l'autre
        for (int slot = 1; slot < stock.getContainerSize(); slot++) {
            stock.setItem(slot, new ItemStack(Items.STONE, 64));
        }
        helper.assertTrue(provider.run(ore()).isEmpty() && count(machine, Items.IRON_ORE) == 1, "le nord recoit le minerai");
        machine.setItem(1, new ItemStack(Items.RAW_IRON, 2));
        StorageNetwork network = accepting(Items.RAW_IRON, 4);
        provider.pullAwaited(network);
        helper.assertTrue(count(machine, Items.RAW_IRON) == 0, "le fer de la machine servie est tire");
        helper.assertTrue(count(stock, Items.RAW_IRON) == 2, "le coffre jamais servi garde son fer");

        machine.clearContent();
        helper.setBlock(CENTER.north(), Blocks.AIR);
        ChestBlockEntity replaced = chest(helper, CENTER.north());
        replaced.setItem(0, new ItemStack(Items.RAW_IRON, 2));
        provider.pullAwaited(network);
        helper.assertTrue(count(replaced, Items.RAW_IRON) == 2, "un coffre pose a la place de la machine n'est pas vide");
        helper.succeed();
    }

    /** Un reseau en ligne qui attend {@code amount} {@code item} et prend tout ce qu'on lui verse. */
    private static StorageNetwork accepting(Item item, long amount) {
        return new StorageNetwork() {
            @Override
            public boolean isActive() {
                return true;
            }

            @Override
            public ItemStack insert(ItemStack stack, boolean simulate) {
                return ItemStack.EMPTY;
            }

            @Override
            public ItemStack extract(ItemStack template, int count, boolean simulate) {
                return ItemStack.EMPTY;
            }

            @Override
            public List<StoredItem> list() {
                return List.of();
            }

            @Override
            public long used() {
                return 0;
            }

            @Override
            public long capacity() {
                return 0;
            }

            @Override
            public Map<CraftKey, Long> awaited() {
                return Map.of(key(item), amount);
            }
        };
    }

    /**
     * L'amelioration de capacite : chacune ouvre une page de neuf motifs, trois au plus (36 motifs). Une page fermee garde ses motifs, qui ne
     * servent plus mais se reprennent. Un fournisseur d'avant (neuf cases) se relit dans la premiere page.
     */
    @GameTest(template = "empty5")
    public static void capacityUpgradesOpenPages(GameTestHelper helper) {
        PatternProviderBlockEntity provider = allSides(helper, CENTER, Direction.NORTH);
        var slots = provider.guiItems();
        ItemStack pattern = processingStack(ore());
        ItemStack capacity = new ItemStack(PikoItems.CAPACITY_UPGRADE.get());
        helper.assertTrue(slots.getSlots() == PatternProviderBlockEntity.MAX_SLOTS + 1 && PatternProviderBlockEntity.MAX_SLOTS == 36,
                "36 cases de motifs et celle de l'amelioration");
        helper.assertTrue(provider.openPages() == 1 && provider.openSlots() == 9, "une page sans amelioration");
        helper.assertFalse(slots.isItemValid(9, pattern), "la page 2 est fermee");
        helper.assertTrue(slots.isItemValid(PatternProviderBlockEntity.UPGRADE_SLOT, capacity), "l'amelioration de capacite entre");
        helper.assertFalse(slots.isItemValid(PatternProviderBlockEntity.UPGRADE_SLOT, new ItemStack(PikoItems.SPEED_UPGRADE.get())),
                "pas une amelioration de vitesse");
        helper.assertFalse(slots.isItemValid(PatternProviderBlockEntity.UPGRADE_SLOT, pattern), "ni un motif");
        helper.assertTrue(slots.insertItem(PatternProviderBlockEntity.UPGRADE_SLOT, capacity.copyWithCount(4), false).getCount() == 1,
                "trois ameliorations au plus");
        helper.assertTrue(provider.openPages() == 4 && provider.openSlots() == 36, "quatre pages, 36 motifs");
        helper.assertTrue(provider.guiValue(GuiValue.PAGES_OPEN) == 4, "l'ecran le lit");
        helper.assertTrue(slots.insertItem(35, pattern.copy(), false).isEmpty(), "un motif dans la derniere case");
        helper.assertTrue(provider.heldPatterns().size() == 2, "il porte les deux motifs : " + provider.heldPatterns());
        helper.assertTrue(provider.accessSlots().getSlots() == 36, "le terminal d'acces voit les 36 cases");
        helper.assertTrue(provider.guiValue(GuiValue.PAGES_USED) == (1 | 1 << 3), "pages 1 et 4 occupees");

        MachineMenu menu = new MachineMenu(1, fakePlayer(helper, "piko_provider_pages", GameType.SURVIVAL).getInventory(), provider);
        helper.assertTrue(menu.slots.get(0).isActive() && !menu.slots.get(9).isActive(), "page 1 : ses cases seules");
        menu.setPage(2);
        helper.assertTrue(!menu.slots.get(0).isActive() && menu.slots.get(9).isActive(), "page 2 : ses cases seules");
        helper.assertTrue(menu.slots.get(PatternProviderBlockEntity.UPGRADE_SLOT).isActive(), "l'amelioration se voit sur toutes les pages");

        helper.assertTrue(slots.extractItem(PatternProviderBlockEntity.UPGRADE_SLOT, 3, false).getCount() == 3, "les ameliorations se retirent");
        helper.assertTrue(provider.openPages() == 1, "une page");
        helper.assertTrue(provider.heldPatterns().size() == 1, "le motif d'une page fermee ne sert plus : " + provider.heldPatterns());
        helper.assertTrue(provider.guiValue(GuiValue.PAGES_USED) == (1 | 1 << 3), "mais il y est toujours");
        helper.assertTrue(provider.accessSlots().getSlots() == 9, "le terminal d'acces ne voit que la page ouverte");
        helper.assertTrue(!slots.extractItem(35, 1, false).isEmpty(), "il se reprend");

        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = provider.saveWithoutMetadata(registries);
        saved.getCompound("patterns").putInt("Size", 9);
        provider.guiItems().setStackInSlot(0, ItemStack.EMPTY);
        provider.loadWithComponents(saved, registries);
        helper.assertTrue(slots.getSlots() == PatternProviderBlockEntity.MAX_SLOTS + 1, "un fournisseur d'avant garde toutes ses cases");
        helper.assertTrue(provider.heldPatterns().size() == 1, "son motif est dans la premiere page");
        helper.succeed();
    }
}
