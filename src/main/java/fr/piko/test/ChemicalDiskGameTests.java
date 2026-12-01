package fr.piko.test;

import static fr.piko.test.InventoryInterfaceGameTests.find;
import static fr.piko.test.InventoryInterfaceGameTests.network;
import static fr.piko.test.InventoryInterfaceGameTests.player;
import static fr.piko.test.InventoryInterfaceGameTests.terminal;

import fr.piko.Piko;
import fr.piko.compat.mekanism.MekanismChemicals;
import fr.piko.compat.mekanism.MekanismCompat;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.storage.DiskData;
import fr.piko.storage.DiskDriveBlockEntity;
import fr.piko.storage.DiskStore;
import fr.piko.storage.ExporterBlockEntity;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.TransferBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Disque chimique (fiche 13) : le reseau, un importeur ou un exportateur au-dessus du cable, tourne vers l'est, et une cuve
 * chimique de Mekanism au bout. Sans Mekanism, le disque est inactif : les tests qui demandent Mekanism reussissent tout de suite, comme ceux de
 * Create ; ceux de « sans Mekanism » ne verifient que ce cas.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class ChemicalDiskGameTests {
    static final BlockPos TRANSFER = new BlockPos(1, 2, 1);
    static final BlockPos TANK = new BlockPos(2, 2, 1);
    static final ResourceLocation HYDROGEN = ResourceLocation.fromNamespaceAndPath("mekanism", "hydrogen");
    static final ResourceLocation OXYGEN = ResourceLocation.fromNamespaceAndPath("mekanism", "oxygen");
    static final ResourceLocation NUCLEAR_WASTE = ResourceLocation.fromNamespaceAndPath("mekanism", "nuclear_waste");
    static final ResourceLocation BASIC_TANK = ResourceLocation.fromNamespaceAndPath("mekanism", "basic_chemical_tank");
    static final ResourceLocation WASTE_BARREL = ResourceLocation.fromNamespaceAndPath("mekanism", "radioactive_waste_barrel");

    static ItemStack chemicalDisk(GameTestHelper helper, ResourceLocation chemical, long amount) {
        ItemStack stack = new ItemStack(PikoItems.CHEMICAL_DISK_64.get());
        if (amount > 0) {
            DiskData data = DiskStore.data(helper.getLevel().getServer(), stack);
            data.setChemical(chemical, amount);
            DiskStore.written(stack, data);
        }
        return stack;
    }

    /**
     * Un bloc de Mekanism pose comme par un joueur, sa face avant tournee vers {@code front} s'il en a une : la configuration de ses faces vient
     * des composants de l'objet. La cuve chimique ne laisse sortir que par sa face avant, et entrer que par les autres.
     */
    static void mekanismBlock(GameTestHelper helper, BlockPos pos, ResourceLocation id, Direction front) {
        BlockState state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        for (var property : state.getProperties()) {
            if (property.getName().equals("facing") && property instanceof DirectionProperty facing && facing.getPossibleValues().contains(front)) {
                state = state.setValue(facing, front);
            }
        }
        helper.setBlock(pos, state);
        helper.getLevel().getBlockEntity(helper.absolutePos(pos)).applyComponentsFromItemStack(new ItemStack(state.getBlock()));
    }

    static void tank(GameTestHelper helper, Direction front) {
        mekanismBlock(helper, TANK, BASIC_TANK, front);
    }

    /** Ce que le bloc contient, lu par le cote {@code null} (la vue en lecture seule de Mekanism). */
    static long inBlock(GameTestHelper helper, BlockPos pos, ResourceLocation chemical) {
        return MekanismChemicals.amount(helper.getLevel(), helper.absolutePos(pos), null, chemical);
    }

    static long inTank(GameTestHelper helper, ResourceLocation chemical) {
        return inBlock(helper, TANK, chemical);
    }

    static long onNetwork(GameTestHelper helper, ResourceLocation chemical) {
        StorageNetwork network = find(helper);
        return network == null ? -1 : network.chemicals().getOrDefault(chemical, 0L);
    }

    /** Sans Mekanism : le disque entre dans le lecteur et garde ce qu'il a, mais le reseau ne prend rien, et l'infobulle le dit. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void withoutMekanismTheDiskIsInactive(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        DiskData data = new DiskData();
        data.setChemical(HYDROGEN, 5_000);
        DiskData loaded = DiskData.load(data.save(new CompoundTag(), registries), registries);
        helper.assertTrue(loaded.chemical(HYDROGEN) == 5_000, "le compte est relu : " + loaded.chemical(HYDROGEN));
        helper.assertTrue(DiskData.load(new CompoundTag(), registries).chemicals().isEmpty(), "un ancien disque : aucun produit");
        ItemStack disk = chemicalDisk(helper, HYDROGEN, 5_000);
        helper.assertTrue(DiskDriveBlockEntity.isDisk(disk), "le lecteur l'accepte");
        if (MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        List<Component> tooltip = new ArrayList<>();
        disk.getItem().appendHoverText(disk, Item.TooltipContext.of(helper.getLevel()), tooltip, TooltipFlag.NORMAL);
        String text = tooltip.stream().map(Component::getString).reduce("", String::concat);
        helper.assertTrue(text.contains("Mekanism"), "l'infobulle dit qu'il faut Mekanism : " + text);
        network(helper, disk);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(find(helper) != null && find(helper).isActive(), "reseau en ligne"))
                .thenExecute(() -> {
                    StorageNetwork network = find(helper);
                    helper.assertTrue(network.insertChemical(HYDROGEN, 1_000, false) == 0, "le reseau ne prend rien");
                    helper.assertTrue(network.chemicalCapacity() == 64_000, "mais compte la place : " + network.chemicalCapacity());
                    helper.assertTrue(onNetwork(helper, HYDROGEN) == 5_000, "et garde l'hydrogene du disque : " + onNetwork(helper, HYDROGEN));
                })
                .thenSucceed();
    }

    /** L'importeur vide la cuve de Mekanism dans le disque, par sa face avant (sa sortie). */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void importerStoresTheTankChemical(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        network(helper, chemicalDisk(helper, HYDROGEN, 0));
        helper.setBlock(TRANSFER, PikoBlocks.IMPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.EAST));
        tank(helper, Direction.WEST);
        long poured = MekanismChemicals.fill(helper.getLevel(), helper.absolutePos(TANK), Direction.UP, HYDROGEN, 4_000);
        helper.assertTrue(poured == 4_000, "la cuve a recu l'hydrogene : " + poured);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(inTank(helper, HYDROGEN) == 0, "la cuve s'est videe : " + inTank(helper, HYDROGEN)))
                .thenExecute(() -> helper.assertTrue(onNetwork(helper, HYDROGEN) == 4_000, "le disque l'a : " + onNetwork(helper, HYDROGEN)))
                .thenSucceed();
    }

    /** L'exportateur, une cuve d'hydrogene en filtre, remplit la cuve touchee avec l'hydrogene du disque, et rien d'autre. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void exporterFillsTheTankWithTheFilterChemical(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        ItemStack disk = chemicalDisk(helper, HYDROGEN, 3_000);
        DiskData data = DiskStore.data(helper.getLevel().getServer(), disk);
        data.setChemical(OXYGEN, 2_000);
        DiskStore.written(disk, data);
        network(helper, disk);
        helper.setBlock(TRANSFER, PikoBlocks.EXPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.EAST));
        tank(helper, Direction.EAST);
        ItemStack filter = new ItemStack(BuiltInRegistries.ITEM.get(BASIC_TANK));
        helper.assertTrue(MekanismChemicals.fill(filter, HYDROGEN, 1) == 1, "le filtre tient de l'hydrogene");
        ExporterBlockEntity exporter = helper.getBlockEntity(TRANSFER);
        exporter.filter().setStackInSlot(0, filter);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(inTank(helper, HYDROGEN) == 3_000, "la cuve a l'hydrogene : " + inTank(helper, HYDROGEN)))
                .thenExecute(() -> {
                    helper.assertTrue(onNetwork(helper, HYDROGEN) == 0, "le disque n'en a plus : " + onNetwork(helper, HYDROGEN));
                    helper.assertTrue(onNetwork(helper, OXYGEN) == 2_000, "l'oxygene reste : " + onNetwork(helper, OXYGEN));
                    helper.assertTrue(inTank(helper, OXYGEN) == 0, "la cuve n'a pas d'oxygene");
                    helper.assertTrue(MekanismChemicals.amount(exporter.filter().getStackInSlot(0), HYDROGEN) == 1, "le filtre n'a pas bouge");
                })
                .thenSucceed();
    }

    /**
     * Un filtre Piko dans l'importeur : une cuve d'oxygene en liste blanche laisse l'hydrogene dans la cuve ; une cuve d'hydrogene le
     * laisse passer.
     */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void importerFilterChoosesTheChemical(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        network(helper, chemicalDisk(helper, HYDROGEN, 0));
        helper.setBlock(TRANSFER, PikoBlocks.IMPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.EAST));
        tank(helper, Direction.WEST);
        long poured = MekanismChemicals.fill(helper.getLevel(), helper.absolutePos(TANK), Direction.UP, HYDROGEN, 4_000);
        helper.assertTrue(poured == 4_000, "la cuve a recu l'hydrogene : " + poured);
        fr.piko.storage.ImporterBlockEntity importer = helper.getBlockEntity(TRANSFER);
        importer.filterSlot().setStackInSlot(0, pikoFilter(helper, OXYGEN));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(find(helper) != null && find(helper).isActive(), "reseau en ligne"))
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(inTank(helper, HYDROGEN) == 4_000, "le filtre a l'oxygene laisse l'hydrogene : " + inTank(helper, HYDROGEN));
                    importer.filterSlot().setStackInSlot(0, pikoFilter(helper, HYDROGEN));
                })
                .thenWaitUntil(() -> helper.assertTrue(inTank(helper, HYDROGEN) == 0, "puis la cuve se vide : " + inTank(helper, HYDROGEN)))
                .thenExecute(() -> helper.assertTrue(onNetwork(helper, HYDROGEN) == 4_000, "le disque l'a : " + onNetwork(helper, HYDROGEN)))
                .thenSucceed();
    }

    /** Un filtre Piko dans l'exportateur : sa cuve d'hydrogene remplit la cuve touchee, l'oxygene reste au reseau. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void exporterPikoFilterSendsTheChemical(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        ItemStack disk = chemicalDisk(helper, HYDROGEN, 3_000);
        DiskData data = DiskStore.data(helper.getLevel().getServer(), disk);
        data.setChemical(OXYGEN, 2_000);
        DiskStore.written(disk, data);
        network(helper, disk);
        helper.setBlock(TRANSFER, PikoBlocks.EXPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.EAST));
        tank(helper, Direction.EAST);
        ExporterBlockEntity exporter = helper.getBlockEntity(TRANSFER);
        exporter.filter().setStackInSlot(0, pikoFilter(helper, HYDROGEN));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(inTank(helper, HYDROGEN) == 3_000, "la cuve a l'hydrogene : " + inTank(helper, HYDROGEN)))
                .thenExecute(() -> {
                    helper.assertTrue(onNetwork(helper, OXYGEN) == 2_000, "l'oxygene reste : " + onNetwork(helper, OXYGEN));
                    helper.assertTrue(inTank(helper, OXYGEN) == 0, "la cuve n'a pas d'oxygene");
                })
                .thenSucceed();
    }

    /** Un objet filtre Piko dont la seule case est une cuve de base qui tient {@code chemical}. */
    private static ItemStack pikoFilter(GameTestHelper helper, ResourceLocation chemical) {
        ItemStack model = new ItemStack(BuiltInRegistries.ITEM.get(BASIC_TANK));
        helper.assertTrue(MekanismChemicals.fill(model, chemical, 1) == 1, "le modele tient " + chemical);
        return fr.piko.filter.PikoFilterItem.stackOf(fr.piko.filter.PikoFilter.EMPTY.with(0, model));
    }

    /**
     * Un produit radioactif n'entre pas : ni par le reseau, ni par l'importeur, qui le laisse dans le baril a dechets radioactifs (la cuve de
     * base de Mekanism, elle, n'en prend pas). L'importeur est sous le baril, tourne vers lui.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void radioactiveChemicalsAreRefused(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        BlockPos barrel = TRANSFER.above();
        network(helper, chemicalDisk(helper, HYDROGEN, 0));
        helper.setBlock(TRANSFER, PikoBlocks.IMPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        mekanismBlock(helper, barrel, WASTE_BARREL, Direction.NORTH);
        long poured = MekanismChemicals.fill(helper.getLevel(), helper.absolutePos(barrel), Direction.UP, NUCLEAR_WASTE, 1_000);
        helper.assertTrue(poured == 1_000, "le baril a recu les dechets : " + poured);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(find(helper) != null && find(helper).isActive(), "reseau en ligne"))
                .thenExecute(() -> {
                    StorageNetwork network = find(helper);
                    helper.assertTrue(network.insertChemical(NUCLEAR_WASTE, 1_000, false) == 0, "les dechets nucleaires sont refuses");
                    helper.assertTrue(network.insertChemical(ResourceLocation.fromNamespaceAndPath("piko", "inconnu"), 1_000, false) == 0,
                            "un produit inconnu aussi");
                    helper.assertTrue(network.insertChemical(HYDROGEN, 1_000, true) == 1_000, "l'hydrogene entre");
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    // le baril en defait un peu de lui-meme (1 mB par seconde) : il en reste presque tout
                    long left = inBlock(helper, barrel, NUCLEAR_WASTE);
                    helper.assertTrue(left >= 990, "les dechets restent dans le baril : " + left);
                    helper.assertTrue(find(helper).chemicals().isEmpty(), "le disque est vide : " + find(helper).chemicals());
                })
                .thenSucceed();
    }

    /** Le terminal voit les produits ; une cuve tenue pleine s'y vide, vide elle se remplit du produit clique. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void terminalEmptiesAndFillsTheHeldTank(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        network(helper, chemicalDisk(helper, OXYGEN, 2_000));
        var player = player(helper, "piko_chimie_terminal");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(find(helper) != null && find(helper).isActive(), "reseau en ligne"))
                .thenExecute(() -> {
                    TerminalMenu menu = terminal(helper, player);
                    var resources = menu.resources();
                    helper.assertTrue(resources.chemicalCapacity() == 64_000 && resources.chemicalUsed() == 2_000,
                            "le terminal voit la place : " + resources.chemicalUsed() + " / " + resources.chemicalCapacity());
                    helper.assertTrue(resources.chemicals().size() == 1 && resources.chemicals().get(0).id().equals(OXYGEN),
                            "et l'oxygene : " + resources.chemicals());
                    ItemStack held = new ItemStack(BuiltInRegistries.ITEM.get(BASIC_TANK));
                    MekanismChemicals.fill(held, HYDROGEN, 1_500);
                    menu.setCarried(held);
                    menu.handleChemical(false, HYDROGEN);
                    helper.assertTrue(MekanismChemicals.amount(menu.getCarried(), HYDROGEN) == 0, "la cuve tenue s'est videe");
                    helper.assertTrue(onNetwork(helper, HYDROGEN) == 1_500, "dans le disque : " + onNetwork(helper, HYDROGEN));
                    menu.handleChemical(true, OXYGEN);
                    helper.assertTrue(MekanismChemicals.amount(menu.getCarried(), OXYGEN) == 2_000,
                            "elle s'est remplie d'oxygene : " + MekanismChemicals.amount(menu.getCarried(), OXYGEN));
                    helper.assertTrue(onNetwork(helper, OXYGEN) == 0, "le disque n'en a plus : " + onNetwork(helper, OXYGEN));
                })
                .thenSucceed();
    }
}
