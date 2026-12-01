package fr.pikofarm.test;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.machine.FarmNetwork;
import fr.pikofarm.machine.computer.ResearchComputerBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmComponents;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.registry.FarmKinds;
import fr.pikofarm.research.ResearchDiskItem;
import fr.pikofarm.research.ResearchState;
import fr.pikofarm.research.ResearchTree;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ResearchGameTests {
    private static final BlockPos COMPUTER = new BlockPos(1, 1, 1);

    private ResearchGameTests() {}

    static ItemStack disk(String... nodes) {
        ItemStack disk = new ItemStack(FarmItems.RESEARCH_DISK.get());
        disk.set(FarmComponents.RESEARCH.get(), new ResearchState(Set.of(nodes), Set.of()));
        return disk;
    }

    static ResearchComputerBlockEntity computer(GameTestHelper helper, BlockPos pos, ItemStack disk, long data) {
        helper.setBlock(pos, FarmBlocks.RESEARCH_COMPUTER.get());
        ResearchComputerBlockEntity computer = (ResearchComputerBlockEntity) helper.getBlockEntity(pos);
        computer.getEnergy().setStored(computer.getEnergy().getMaxEnergyStored());
        computer.items().setStackInSlot(ResearchComputerBlockEntity.DISK, disk);
        computer.dataStore().insert(Unit.INSTANCE, data, false);
        return computer;
    }

    private static void refused(GameTestHelper helper, Optional<Component> result, String why) {
        helper.assertTrue(result.isPresent(), "la recherche devait etre refusee : " + why);
    }

    @GameTest(template = "empty")
    public static void researchNeedsParentDataAndItems(GameTestHelper helper) {
        ResearchComputerBlockEntity computer = computer(helper, COMPUTER, disk(), 0);
        refused(helper, computer.start(ResearchTree.BASIC_SYNTHESIS), "parent manquant");
        refused(helper, computer.start(ResearchTree.DNA_EXTRACTION), "pas de donnees");
        computer.dataStore().insert(Unit.INSTANCE, 200, false);
        helper.assertTrue(computer.start(ResearchTree.DNA_EXTRACTION).isEmpty(), "200 donnees suffisent a l'extraction");
        helper.assertValueEqual(computer.dataStore().used(), 0L, "les 200 donnees sont prises");
        refused(helper, computer.start(ResearchTree.DNA_EXTRACTION), "deja en cours");
        refused(helper, computer.start("inexistant"), "noeud inconnu");

        ResearchComputerBlockEntity second = computer(helper, new BlockPos(1, 2, 1), disk(ResearchTree.DNA_EXTRACTION), 600);
        refused(helper, second.start(ResearchTree.ENERGY_RESEARCH), "sans les 16 redstone");
        refused(helper, second.start(ResearchTree.DNA_EXTRACTION), "deja faite");
        refused(helper, second.start(ResearchTree.BASIC_SYNTHESIS), "sans fiole d'ADN");
        helper.assertValueEqual(second.dataStore().used(), 600L, "un refus ne prend rien");

        ResearchComputerBlockEntity empty = computer(helper, new BlockPos(1, 1, 2), ItemStack.EMPTY, 600);
        refused(helper, empty.start(ResearchTree.DNA_EXTRACTION), "pas de disque");
        helper.succeed();
    }

    /** la synthese de la matiere demande la synthese de base et la recherche energetique. */
    @GameTest(template = "empty")
    public static void matterSynthesisNeedsBothParents(GameTestHelper helper) {
        ResearchComputerBlockEntity half = computer(helper, COMPUTER, disk(ResearchTree.DNA_EXTRACTION, ResearchTree.BASIC_SYNTHESIS), 1_500);
        half.items().setStackInSlot(1, new ItemStack(Items.QUARTZ, 8));
        half.items().setStackInSlot(2, new ItemStack(Items.AMETHYST_SHARD, 8));
        refused(helper, half.start(ResearchTree.MATTER_SYNTHESIS), "sans la recherche energetique");
        ResearchComputerBlockEntity both = computer(helper, new BlockPos(1, 2, 1),
                disk(ResearchTree.DNA_EXTRACTION, ResearchTree.BASIC_SYNTHESIS, ResearchTree.ENERGY_RESEARCH), 1_500);
        both.items().setStackInSlot(1, new ItemStack(Items.QUARTZ, 8));
        both.items().setStackInSlot(2, new ItemStack(Items.AMETHYST_SHARD, 8));
        helper.assertTrue(both.start(ResearchTree.MATTER_SYNTHESIS).isEmpty(), "les deux parents suffisent");
        helper.assertValueEqual(ResearchTree.node(ResearchTree.MATTER_SYNTHESIS).map(n -> n.x() * 10 + n.y()).orElse(-1), 31, "le noeud en (3, 1)");
        helper.succeed();
    }

    /** 1 500 donnees, 8 quartz et 8 eclats d'amethyste sont pris, et ne reviennent pas. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void matterSynthesisConsumesQuartzAndAmethyst(GameTestHelper helper) {
        ResearchComputerBlockEntity computer = computer(helper, COMPUTER,
                disk(ResearchTree.DNA_EXTRACTION, ResearchTree.BASIC_SYNTHESIS, ResearchTree.ENERGY_RESEARCH), 1_600);
        computer.items().setStackInSlot(1, new ItemStack(Items.QUARTZ, 10));
        computer.items().setStackInSlot(2, new ItemStack(Items.AMETHYST_SHARD, 9));
        helper.assertTrue(computer.start(ResearchTree.MATTER_SYNTHESIS).isEmpty(), "la recherche demarre");
        helper.assertValueEqual(computer.dataStore().used(), 100L, "1 500 donnees prises");
        helper.runAtTickTime(640, () -> {
            helper.assertTrue(ResearchDiskItem.state(computer.items().getStackInSlot(0)).has(ResearchTree.MATTER_SYNTHESIS), "faite");
            int quartz = 0, amethyst = 0;
            for (int slot = 1; slot < computer.items().getSlots(); slot++) {
                ItemStack stack = computer.items().getStackInSlot(slot);
                quartz += stack.is(Items.QUARTZ) ? stack.getCount() : 0;
                amethyst += stack.is(Items.AMETHYST_SHARD) ? stack.getCount() : 0;
            }
            helper.assertValueEqual(quartz, 2, "8 quartz consommes");
            helper.assertValueEqual(amethyst, 1, "8 eclats consommes");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void researchTakesTimeAndEnergy(GameTestHelper helper) {
        ResearchComputerBlockEntity computer = computer(helper, COMPUTER, disk(ResearchTree.DNA_EXTRACTION), 600);
        computer.items().setStackInSlot(1, new ItemStack(Items.REDSTONE, 20));
        int before = computer.getEnergy().getEnergyStored();
        helper.assertTrue(computer.start(ResearchTree.ENERGY_RESEARCH).isEmpty(), "la recherche demarre");
        helper.assertValueEqual(computer.items().getStackInSlot(1).getCount(), 4, "16 redstone consommees");
        helper.runAtTickTime(560, () -> helper.assertFalse(ResearchDiskItem.state(computer.items().getStackInSlot(0))
                .has(ResearchTree.ENERGY_RESEARCH), "trop tot"));
        helper.runAtTickTime(640, () -> {
            helper.assertTrue(ResearchDiskItem.state(computer.items().getStackInSlot(0)).has(ResearchTree.ENERGY_RESEARCH),
                    "le noeud doit etre sur le disque");
            int used = before - computer.getEnergy().getEnergyStored();
            helper.assertValueEqual(used, 600 * 50, "600 ticks a 50 FE/t");
            helper.assertValueEqual(computer.dataStore().used(), 0L, "les donnees sont depensees");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void basicSynthesisReturnsTheVial(GameTestHelper helper) {
        ResearchComputerBlockEntity computer = computer(helper, COMPUTER, disk(ResearchTree.DNA_EXTRACTION), 600);
        ItemStack vial = DnaVialItem.of(new Dna(PikoFarm.id("iron"), 55));
        computer.items().setStackInSlot(2, vial.copy());
        helper.assertTrue(computer.start(ResearchTree.BASIC_SYNTHESIS).isEmpty(), "la synthese de base demarre");
        helper.assertTrue(computer.items().getStackInSlot(2).isEmpty(), "la fiole est gardee pendant la recherche");
        helper.runAtTickTime(640, () -> {
            helper.assertTrue(ResearchDiskItem.state(computer.items().getStackInSlot(0)).has(ResearchTree.BASIC_SYNTHESIS), "faite");
            boolean back = false;
            for (int slot = 1; slot < computer.items().getSlots(); slot++) {
                back |= ItemStack.isSameItemSameComponents(computer.items().getStackInSlot(slot), vial);
            }
            helper.assertTrue(back, "la fiole revient intacte");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void networkSeesUnionOfDisks(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        computer(helper, new BlockPos(1, 2, 1), disk(ResearchTree.DNA_EXTRACTION), 0);
        computer(helper, new BlockPos(1, 1, 0), disk(ResearchTree.ENERGY_RESEARCH), 0);
        helper.succeedWhen(() -> {
            helper.assertTrue(FarmTestNetworks.active(helper), "reseau actif");
            ResearchState state = FarmNetwork.research(helper.getLevel(), helper.absolutePos(new BlockPos(2, 1, 1)));
            helper.assertTrue(state.has(ResearchTree.DNA_EXTRACTION) && state.has(ResearchTree.ENERGY_RESEARCH),
                    "le reseau voit les deux disques : " + state);
            helper.assertTrue(state.has(ResearchTree.ANALYSIS), "l'analyse est toujours acquise");
        });
    }

    @GameTest(template = "empty")
    public static void noDiskNoResearch(GameTestHelper helper) {
        ResearchState state = FarmNetwork.research(helper.getLevel(), helper.absolutePos(new BlockPos(2, 1, 1)));
        helper.assertFalse(state.has(ResearchTree.DNA_EXTRACTION), "sans reseau, rien n'est debloque");
        helper.assertTrue(state.has(ResearchTree.ANALYSIS), "sauf l'analyse");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void researchDiskSurvivesSaveAndLoad(GameTestHelper helper) {
        ItemStack disk = new ItemStack(FarmItems.RESEARCH_DISK.get());
        ResearchState state = new ResearchState(Set.of(ResearchTree.DNA_EXTRACTION, ResearchTree.ENERGY_RESEARCH),
                Set.of(PikoFarm.id("iron"), PikoFarm.id("gold")));
        disk.set(FarmComponents.RESEARCH.get(), state);
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Tag saved = ItemStack.CODEC.encodeStart(ops, disk).getOrThrow();
        ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
        helper.assertValueEqual(ResearchDiskItem.state(loaded), state, "le disque de recherche relu");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void researchDataGoesToComputer(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        ResearchComputerBlockEntity computer = computer(helper, new BlockPos(1, 2, 1), disk(), 0);
        helper.succeedWhen(() -> {
            helper.assertTrue(FarmTestNetworks.active(helper), "reseau actif");
            long in = FarmTestNetworks.network(helper).insertResource(FarmKinds.RESEARCH_DATA.get(), Unit.INSTANCE, 50, false);
            helper.assertValueEqual(in, 50L, "50 donnees entrent");
            helper.assertValueEqual(computer.dataStore().used(), 50L, "elles sont dans l'ordinateur");
        });
    }

    @GameTest(template = "empty")
    public static void brokenComputerDropsDisk(GameTestHelper helper) {
        computer(helper, COMPUTER, disk(ResearchTree.DNA_EXTRACTION), 0);
        helper.destroyBlock(COMPUTER);
        boolean found = false;
        for (ItemEntity item : helper.getEntities(EntityType.ITEM)) {
            ItemStack stack = item.getItem();
            found |= stack.is(FarmItems.RESEARCH_DISK.get()) && ResearchDiskItem.state(stack).has(ResearchTree.DNA_EXTRACTION);
        }
        helper.assertTrue(found, "le disque tombe avec ses noeuds");
        helper.succeed();
    }

    /** Les donnees de recherche suivent l'ordinateur casse, puis repose. */
    @GameTest(template = "empty")
    public static void brokenComputerKeepsItsData(GameTestHelper helper) {
        ResearchComputerBlockEntity computer = computer(helper, COMPUTER, ItemStack.EMPTY, 500);
        BlockState state = helper.getBlockState(COMPUTER);
        ItemStack drop = Block.getDrops(state, helper.getLevel(), helper.absolutePos(COMPUTER), computer).stream()
                .filter(stack -> stack.is(FarmBlocks.RESEARCH_COMPUTER.get().asItem())).findFirst().orElse(ItemStack.EMPTY);
        helper.assertFalse(drop.isEmpty(), "l'ordinateur se lache");
        helper.setBlock(COMPUTER, net.minecraft.world.level.block.Blocks.AIR);
        helper.setBlock(COMPUTER, FarmBlocks.RESEARCH_COMPUTER.get());
        ResearchComputerBlockEntity placed = (ResearchComputerBlockEntity) helper.getBlockEntity(COMPUTER);
        placed.applyComponentsFromItemStack(drop);
        helper.assertValueEqual(placed.dataStore().used(), 500L, "les 500 donnees reviennent avec l'objet");
        helper.succeed();
    }

    /** I1 : casser l'ordinateur pendant une recherche rend ce qu'elle a coute (donnees dans l'objet, redstone au sol). */
    @GameTest(template = "empty")
    public static void brokenComputerRefundsItsRunningResearch(GameTestHelper helper) {
        ResearchComputerBlockEntity computer = computer(helper, COMPUTER, disk(ResearchTree.DNA_EXTRACTION), 600);
        computer.items().setStackInSlot(1, new ItemStack(Items.REDSTONE, 16));
        helper.assertTrue(computer.start(ResearchTree.ENERGY_RESEARCH).isEmpty(), "la recherche demarre");
        helper.assertValueEqual(computer.dataStore().used(), 0L, "les 600 donnees sont prises");
        BlockState state = helper.getBlockState(COMPUTER);
        ItemStack drop = Block.getDrops(state, helper.getLevel(), helper.absolutePos(COMPUTER), computer).stream()
                .filter(stack -> stack.is(FarmBlocks.RESEARCH_COMPUTER.get().asItem())).findFirst().orElse(ItemStack.EMPTY);
        helper.setBlock(COMPUTER, net.minecraft.world.level.block.Blocks.AIR);
        int redstone = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(helper.absolutePos(COMPUTER))
                .inflate(3)).stream().filter(e -> e.getItem().is(Items.REDSTONE)).mapToInt(e -> e.getItem().getCount()).sum();
        helper.assertValueEqual(redstone, 16, "les 16 redstone payees ressortent");
        helper.setBlock(COMPUTER, FarmBlocks.RESEARCH_COMPUTER.get());
        ResearchComputerBlockEntity placed = (ResearchComputerBlockEntity) helper.getBlockEntity(COMPUTER);
        placed.applyComponentsFromItemStack(drop);
        helper.assertValueEqual(placed.dataStore().used(), 600L, "les 600 donnees payees reviennent avec l'objet");
        helper.succeed();
    }

    /** I4 : un noeud deja cherche par un autre ordinateur du reseau est refuse, sans rien prendre. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void twoComputersDoNotPayTheSameNode(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        ResearchComputerBlockEntity first = computer(helper, new BlockPos(1, 2, 1), disk(ResearchTree.DNA_EXTRACTION), 600);
        ResearchComputerBlockEntity second = computer(helper, new BlockPos(1, 1, 0), disk(ResearchTree.DNA_EXTRACTION), 600);
        first.items().setStackInSlot(1, new ItemStack(Items.REDSTONE, 16));
        second.items().setStackInSlot(1, new ItemStack(Items.REDSTONE, 16));
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(FarmTestNetworks.active(helper), "reseau actif");
            helper.assertTrue(first.start(ResearchTree.ENERGY_RESEARCH).isEmpty(), "le premier lance la recherche");
            refused(helper, second.start(ResearchTree.ENERGY_RESEARCH), "un autre ordinateur la cherche deja");
            helper.assertValueEqual(second.items().getStackInSlot(1).getCount(), 16, "le second ne paie rien");
            helper.succeed();
        });
    }
}
