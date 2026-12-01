package fr.piko.test;

import fr.piko.Piko;
import fr.piko.generator.GeothermalGeneratorBlockEntity;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.pipe.FluidPipeBlockEntity;
import fr.piko.pipe.ItemPipeBlockEntity;
import fr.piko.pipe.PipeBlock;
import fr.piko.pipe.PipeSide;
import fr.piko.pipe.SideMode;
import fr.piko.pipe.TankBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tuyaux d'objets et de liquides, reservoir, filtre des machines. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class PipeGameTests {
    private static final BlockPos CENTER = new BlockPos(1, 1, 1);

    /** Pose un tuyau comme un joueur (cotes calcules), avec un cote en extraction si demande. */
    private static void pipe(GameTestHelper helper, BlockPos pos, Block block, Direction extract) {
        helper.setBlock(pos, block);
        PipeBlock pipe = (PipeBlock) block;
        pipe.refresh(helper.getLevel(), helper.absolutePos(pos));
        if (extract != null) {
            pipe.setMode(helper.getLevel(), helper.absolutePos(pos), extract, SideMode.EXTRACT);
        }
    }

    private static ChestBlockEntity chest(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Blocks.CHEST);
        return helper.getBlockEntity(pos);
    }

    private static int count(ChestBlockEntity chest, net.minecraft.world.item.Item item) {
        int total = 0;
        for (int i = 0; i < chest.getContainerSize(); i++) {
            if (chest.getItem(i).is(item)) {
                total += chest.getItem(i).getCount();
            }
        }
        return total;
    }

    @GameTest(template = "empty")
    public static void machineRejectsNonIngredient(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.CRUSHER.get());
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(CENTER);
        helper.assertTrue(crusher.automationItems().insertItem(0, new ItemStack(Items.DIRT), true).getCount() == 1, "la terre est refusee");
        helper.assertTrue(crusher.automationItems().insertItem(0, new ItemStack(PikoItems.STELLARITE_ORE.get()), true).isEmpty(), "le minerai est accepte");
        helper.succeed();
    }

    /** Coffre melange -> tuyau en extraction -> broyeur : seuls les minerais passent. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void itemPipeFeedsOnlyIngredients(GameTestHelper helper) {
        ChestBlockEntity chest = chest(helper, new BlockPos(0, 1, 1));
        chest.setItem(0, new ItemStack(Items.DIRT, 4));
        chest.setItem(1, new ItemStack(PikoItems.STELLARITE_ORE.get(), 4));
        helper.setBlock(new BlockPos(2, 1, 1), PikoBlocks.CRUSHER.get());
        pipe(helper, CENTER, PikoBlocks.COSMIC_ITEM_PIPE.get(), Direction.WEST);
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(new BlockPos(2, 1, 1));
        helper.succeedWhen(() -> {
            helper.assertTrue(crusher.guiItems().getStackInSlot(0).getCount() == 4, "4 minerais dans le broyeur");
            helper.assertTrue(count(chest, Items.DIRT) == 4, "la terre reste dans le coffre");
        });
    }

    /** Deux coffres : l'objet va au plus proche (1 tuyau) plutot qu'au plus loin (3 tuyaux). */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void itemGoesToNearestInventory(GameTestHelper helper) {
        ChestBlockEntity source = chest(helper, new BlockPos(0, 1, 2));
        source.setItem(0, new ItemStack(Items.DIAMOND));
        ChestBlockEntity near = chest(helper, new BlockPos(2, 1, 1));
        ChestBlockEntity far = chest(helper, new BlockPos(4, 1, 3));
        for (int x = 1; x <= 4; x++) {
            pipe(helper, new BlockPos(x, 1, 2), PikoBlocks.STEEL_ITEM_PIPE.get(), x == 1 ? Direction.WEST : null);
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(count(near, Items.DIAMOND) == 1, "le diamant arrive au coffre le plus proche");
            helper.assertTrue(count(far, Items.DIAMOND) == 0, "rien au coffre lointain");
        });
    }

    /** La destination disparait pendant le trajet : l'objet revient a la source. */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void itemReturnsToSourceWhenNothingAccepts(GameTestHelper helper) {
        ChestBlockEntity source = chest(helper, new BlockPos(0, 1, 2));
        source.setItem(0, new ItemStack(Items.DIAMOND));
        BlockPos destination = new BlockPos(4, 1, 2);
        chest(helper, destination);
        for (int x = 1; x <= 3; x++) {
            pipe(helper, new BlockPos(x, 1, 2), PikoBlocks.COPPER_ITEM_PIPE.get(), x == 1 ? Direction.WEST : null);
        }
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(count(source, Items.DIAMOND) == 0, "le diamant est parti"))
                .thenExecute(() -> helper.setBlock(destination, Blocks.AIR))
                .thenWaitUntil(() -> helper.assertTrue(count(source, Items.DIAMOND) == 1, "le diamant est revenu"))
                .thenSucceed();
    }

    /** Casser un tuyau pendant le transport : l'objet tombe au sol, rien ne disparait. */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void brokenItemPipeDropsTransit(GameTestHelper helper) {
        ChestBlockEntity source = chest(helper, new BlockPos(0, 1, 2));
        source.setItem(0, new ItemStack(Items.DIAMOND));
        chest(helper, new BlockPos(4, 1, 2));
        for (int x = 1; x <= 3; x++) {
            pipe(helper, new BlockPos(x, 1, 2), PikoBlocks.COPPER_ITEM_PIPE.get(), x == 1 ? Direction.WEST : null);
        }
        BlockPos middle = new BlockPos(2, 1, 2);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(helper.<ItemPipeBlockEntity>getBlockEntity(middle).items().size() == 1, "objet dans le tuyau du milieu"))
                .thenExecute(() -> helper.destroyBlock(middle))
                .thenExecute(() -> helper.assertItemEntityPresent(Items.DIAMOND, middle, 2))
                .thenSucceed();
    }

    /** Modes de cote, objets en transit et parts de liquide survivent a une sauvegarde. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void pipeStateSurvivesSaveLoad(GameTestHelper helper) {
        ChestBlockEntity source = chest(helper, new BlockPos(0, 1, 1));
        source.setItem(0, new ItemStack(Items.DIAMOND, 64));
        chest(helper, new BlockPos(2, 1, 1));
        pipe(helper, CENTER, PikoBlocks.COPPER_ITEM_PIPE.get(), Direction.WEST);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(helper.<ItemPipeBlockEntity>getBlockEntity(CENTER).items().size() == 1, "un objet en transit"))
                .thenExecute(() -> {
                    ItemPipeBlockEntity pipe = helper.getBlockEntity(CENTER);
                    var registries = helper.getLevel().registryAccess();
                    BlockEntity copy = BlockEntity.loadStatic(pipe.getBlockPos(), pipe.getBlockState(), pipe.saveWithFullMetadata(registries), registries);
                    helper.assertTrue(copy instanceof ItemPipeBlockEntity loaded && loaded.mode(Direction.WEST) == SideMode.EXTRACT
                            && loaded.items().size() == 1 && loaded.items().getFirst().stack.is(Items.DIAMOND), "tuyau d'objets restaure");
                    helper.setBlock(new BlockPos(1, 2, 1), PikoBlocks.STEEL_FLUID_PIPE.get());
                    FluidPipeBlockEntity fluid = helper.getBlockEntity(new BlockPos(1, 2, 1));
                    fluid.setShare(new FluidStack(Fluids.LAVA, 1234));
                    BlockEntity fluidCopy = BlockEntity.loadStatic(fluid.getBlockPos(), fluid.getBlockState(), fluid.saveWithFullMetadata(registries), registries);
                    helper.assertTrue(fluidCopy instanceof FluidPipeBlockEntity loaded && loaded.share().getAmount() == 1234
                            && loaded.share().getFluid() == Fluids.LAVA, "part de liquide restauree");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void tankKeepsFluidWhenBroken(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.TANK.get());
        TankBlockEntity tank = helper.getBlockEntity(CENTER);
        tank.tank().fill(new FluidStack(Fluids.LAVA, 5000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        var drops = Block.getDrops(tank.getBlockState(), helper.getLevel(), helper.absolutePos(CENTER), tank);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(PikoItems.TANK.get()), "le reservoir tombe en objet");
        SimpleFluidContent content = drops.getFirst().getOrDefault(PikoDataComponents.FLUID.get(), SimpleFluidContent.EMPTY);
        helper.assertTrue(content.getAmount() == 5000 && content.copy().getFluid() == Fluids.LAVA, "il garde ses 5 000 mB de lave");
        helper.succeed();
    }

    /** Reservoir de lave -> tuyau en extraction -> generateur geothermique. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void fluidPipeCarriesLavaToGeothermal(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 1), PikoBlocks.TANK.get());
        TankBlockEntity tank = helper.getBlockEntity(new BlockPos(0, 1, 1));
        tank.tank().fill(new FluidStack(Fluids.LAVA, 4000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        helper.setBlock(new BlockPos(2, 1, 1), PikoBlocks.GEOTHERMAL_GENERATOR.get());
        pipe(helper, CENTER, PikoBlocks.COPPER_FLUID_PIPE.get(), Direction.WEST);
        GeothermalGeneratorBlockEntity generator = helper.getBlockEntity(new BlockPos(2, 1, 1));
        helper.succeedWhen(() -> helper.assertTrue(generator.tank().getFluidAmount() > 0 || generator.getEnergy().getEnergyStored() > 0,
                "la lave arrive au generateur"));
    }

    /** Un tuyau pose entre un reseau de lave et un reseau d'eau n'en rejoint qu'un : jamais de melange. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void fluidNetworksNeverMix(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 2), PikoBlocks.TANK.get());
        helper.<TankBlockEntity>getBlockEntity(new BlockPos(0, 1, 2)).tank()
                .fill(new FluidStack(Fluids.LAVA, 8000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        helper.setBlock(new BlockPos(4, 1, 2), PikoBlocks.TANK.get());
        helper.<TankBlockEntity>getBlockEntity(new BlockPos(4, 1, 2)).tank()
                .fill(new FluidStack(Fluids.WATER, 8000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        BlockPos lavaPipe = new BlockPos(1, 1, 2);
        BlockPos waterPipe = new BlockPos(3, 1, 2);
        BlockPos middle = new BlockPos(2, 1, 2);
        pipe(helper, lavaPipe, PikoBlocks.COPPER_FLUID_PIPE.get(), Direction.WEST);
        pipe(helper, waterPipe, PikoBlocks.COPPER_FLUID_PIPE.get(), Direction.EAST);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    helper.assertTrue(helper.<FluidPipeBlockEntity>getBlockEntity(lavaPipe).share().getFluid() == Fluids.LAVA, "lave a gauche");
                    helper.assertTrue(helper.<FluidPipeBlockEntity>getBlockEntity(waterPipe).share().getFluid() == Fluids.WATER, "eau a droite");
                })
                .thenExecute(() -> pipe(helper, middle, PikoBlocks.COPPER_FLUID_PIPE.get(), null))
                .thenIdle(40)
                .thenExecute(() -> {
                    var state = helper.getBlockState(middle);
                    boolean west = state.getValue(PipeBlock.SIDES.get(Direction.WEST)) != PipeSide.NONE;
                    boolean east = state.getValue(PipeBlock.SIDES.get(Direction.EAST)) != PipeSide.NONE;
                    helper.assertTrue(west != east, "le nouveau tuyau ne rejoint qu'un seul reseau");
                    helper.assertTrue(helper.<FluidPipeBlockEntity>getBlockEntity(lavaPipe).share().getFluid() == Fluids.LAVA, "toujours de la lave");
                    helper.assertTrue(helper.<FluidPipeBlockEntity>getBlockEntity(waterPipe).share().getFluid() == Fluids.WATER, "toujours de l'eau");
                    FluidStack water = helper.<TankBlockEntity>getBlockEntity(new BlockPos(4, 1, 2)).tank().getFluid();
                    FluidStack lava = helper.<TankBlockEntity>getBlockEntity(new BlockPos(0, 1, 2)).tank().getFluid();
                    helper.assertTrue(water.isEmpty() || water.getFluid() == Fluids.WATER, "le reservoir d'eau ne recoit pas de lave");
                    helper.assertTrue(lava.isEmpty() || lava.getFluid() == Fluids.LAVA, "le reservoir de lave ne recoit pas d'eau");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void wrenchCyclesSideModes(GameTestHelper helper) {
        chest(helper, new BlockPos(2, 1, 1));
        pipe(helper, CENTER, PikoBlocks.COPPER_ITEM_PIPE.get(), null);
        PipeBlock pipe = (PipeBlock) PikoBlocks.COPPER_ITEM_PIPE.get();
        BlockPos at = helper.absolutePos(CENTER);
        var east = PipeBlock.SIDES.get(Direction.EAST);
        helper.assertBlockProperty(CENTER, east, PipeSide.CONNECTED);
        pipe.cycleSide(helper.getLevel(), at, Direction.EAST, null);
        helper.assertBlockProperty(CENTER, east, PipeSide.EXTRACT);
        pipe.cycleSide(helper.getLevel(), at, Direction.EAST, null);
        helper.assertBlockProperty(CENTER, east, PipeSide.NONE);
        pipe.cycleSide(helper.getLevel(), at, Direction.EAST, null);
        helper.assertBlockProperty(CENTER, east, PipeSide.CONNECTED);
        helper.succeed();
    }

    /**
     * Coffre (0,1,2) -> tuyau en extraction (1,1,2) -> tuyau (2,1,2) ; coffre proche (2,1,1) derriere un filtre
     * « diamant » pose sur le cote nord du tuyau, coffre lointain (3,1,2). Les diamants vont au proche, la terre au lointain.
     */
    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void filterSortsItems(GameTestHelper helper) {
        ChestBlockEntity source = chest(helper, new BlockPos(0, 1, 2));
        source.setItem(0, new ItemStack(Items.DIAMOND, 4));
        source.setItem(1, new ItemStack(Items.DIRT, 4));
        ChestBlockEntity near = chest(helper, new BlockPos(2, 1, 1));
        ChestBlockEntity far = chest(helper, new BlockPos(3, 1, 2));
        pipe(helper, new BlockPos(1, 1, 2), PikoBlocks.COSMIC_ITEM_PIPE.get(), Direction.WEST);
        pipe(helper, new BlockPos(2, 1, 2), PikoBlocks.COSMIC_ITEM_PIPE.get(), null);
        ((PipeBlock) PikoBlocks.COSMIC_ITEM_PIPE.get()).refresh(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 2)));
        fr.piko.pipe.ItemPipeBlockEntity middle = helper.getBlockEntity(new BlockPos(2, 1, 2));
        middle.setFilter(Direction.NORTH, fr.piko.filter.PikoFilter.EMPTY.with(0, new ItemStack(Items.DIAMOND)));
        helper.succeedWhen(() -> {
            helper.assertTrue(count(near, Items.DIAMOND) == 4 && count(near, Items.DIRT) == 0, "le coffre filtre ne recoit que les diamants");
            helper.assertTrue(count(far, Items.DIRT) == 4, "la terre va au coffre lointain");
        });
    }

    /**
     * Le filtre ecrit par l'ancien code (une balise {@code filters.north} avec {@code items}, 9 cases, et {@code blacklist}) se relit sur le
     * tuyau : meme montage que {@link #filterSortsItems}, le filtre « diamant » charge depuis cette balise. Les diamants vont au proche, la
     * terre au lointain, comme avant.
     */
    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void oldPipeFilterStillSortsItems(GameTestHelper helper) {
        ChestBlockEntity source = chest(helper, new BlockPos(0, 1, 2));
        source.setItem(0, new ItemStack(Items.DIAMOND, 4));
        source.setItem(1, new ItemStack(Items.DIRT, 4));
        ChestBlockEntity near = chest(helper, new BlockPos(2, 1, 1));
        ChestBlockEntity far = chest(helper, new BlockPos(3, 1, 2));
        pipe(helper, new BlockPos(1, 1, 2), PikoBlocks.COSMIC_ITEM_PIPE.get(), Direction.WEST);
        pipe(helper, new BlockPos(2, 1, 2), PikoBlocks.COSMIC_ITEM_PIPE.get(), null);
        ((PipeBlock) PikoBlocks.COSMIC_ITEM_PIPE.get()).refresh(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 2)));
        ItemPipeBlockEntity middle = helper.getBlockEntity(new BlockPos(2, 1, 2));
        var registries = helper.getLevel().registryAccess();
        middle.loadWithComponents(oldPipeTag(helper, middle, false, new ItemStack(Items.DIAMOND)), registries);
        fr.piko.filter.PikoFilter read = middle.filter(Direction.NORTH);
        helper.assertTrue(read != null && read.count() == 1 && read.get(0).is(Items.DIAMOND) && !read.blacklist() && !read.exact() && read.tags().isEmpty(),
                "l'ancien filtre se relit tel quel : " + (read == null ? null : read.items()));
        helper.succeedWhen(() -> {
            helper.assertTrue(count(near, Items.DIAMOND) == 4 && count(near, Items.DIRT) == 0, "le coffre filtre ne recoit que les diamants");
            helper.assertTrue(count(far, Items.DIRT) == 4, "la terre va au coffre lointain");
        });
    }

    /** L'ancien filtre vide (liste blanche sans modele) fermait son cote : relu, il le ferme toujours ; tout va au coffre lointain. */
    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void oldEmptyPipeFilterStillClosesItsSide(GameTestHelper helper) {
        ChestBlockEntity source = chest(helper, new BlockPos(0, 1, 2));
        source.setItem(0, new ItemStack(Items.DIAMOND, 4));
        ChestBlockEntity near = chest(helper, new BlockPos(2, 1, 1));
        ChestBlockEntity far = chest(helper, new BlockPos(3, 1, 2));
        pipe(helper, new BlockPos(1, 1, 2), PikoBlocks.COSMIC_ITEM_PIPE.get(), Direction.WEST);
        pipe(helper, new BlockPos(2, 1, 2), PikoBlocks.COSMIC_ITEM_PIPE.get(), null);
        ((PipeBlock) PikoBlocks.COSMIC_ITEM_PIPE.get()).refresh(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 2)));
        ItemPipeBlockEntity middle = helper.getBlockEntity(new BlockPos(2, 1, 2));
        middle.loadWithComponents(oldPipeTag(helper, middle, false), helper.getLevel().registryAccess());
        helper.succeedWhen(() -> {
            helper.assertTrue(count(far, Items.DIAMOND) == 4, "les diamants vont au coffre lointain : " + count(far, Items.DIAMOND));
            helper.assertTrue(count(near, Items.DIAMOND) == 0, "le cote au filtre vide reste ferme");
        });
    }

    /**
     * La balise du tuyau telle que l'ancien code l'ecrivait : ses cotes et ses objets en transit tels quels, et un filtre au nord dans l'ancien
     * format (9 cases, {@code items} et {@code blacklist}, rien d'autre).
     */
    private static net.minecraft.nbt.CompoundTag oldPipeTag(GameTestHelper helper, ItemPipeBlockEntity pipe, boolean blacklist, ItemStack... models) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        java.util.List<ItemStack> items = new java.util.ArrayList<>();
        for (int i = 0; i < 9; i++) {
            items.add(i < models.length ? models[i].copyWithCount(1) : ItemStack.EMPTY);
        }
        net.minecraft.nbt.CompoundTag filter = new net.minecraft.nbt.CompoundTag();
        filter.put("items", ItemStack.OPTIONAL_CODEC.listOf().encodeStart(ops, items).getOrThrow());
        filter.putBoolean("blacklist", blacklist);
        net.minecraft.nbt.CompoundTag filters = new net.minecraft.nbt.CompoundTag();
        filters.put("north", filter);
        net.minecraft.nbt.CompoundTag tag = pipe.saveWithoutMetadata(helper.getLevel().registryAccess());
        tag.put("filters", filters);
        return tag;
    }
}
