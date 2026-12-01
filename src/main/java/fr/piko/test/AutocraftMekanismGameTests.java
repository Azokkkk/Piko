package fr.piko.test;

import static fr.piko.test.AutocraftGameTests.key;
import static fr.piko.test.AutocraftGameTests.live;
import static fr.piko.test.AutocraftMachineGameTests.entry;
import static fr.piko.test.AutocraftMachineGameTests.processingStack;
import static fr.piko.test.AutocraftMachineGameTests.provider;

import fr.piko.Piko;
import fr.piko.compat.mekanism.MekanismChemicals;
import fr.piko.compat.mekanism.MekanismCompat;
import fr.piko.registry.PikoBlocks;
import fr.piko.storage.CraftingCoreBlockEntity;
import fr.piko.storage.DiskDriveBlockEntity;
import fr.piko.storage.CraftingProcessorBlockEntity;
import fr.piko.storage.ProcessingPattern;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingJob;
import fr.piko.storage.craft.CraftingMemory;
import fr.piko.storage.craft.CraftingService;
import fr.piko.storage.craft.CraftingService.Launch;
import fr.piko.storage.craft.CraftingService.Status;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Fabrication automatique avec les machines de Mekanism, posees comme par un joueur : la configuration de leurs faces est celle de Mekanism
 * par defaut (toutes les faces en entree, sauf la droite en sortie, le dos pour l'energie et, sur les machines a deux entrees, le dessous pour
 * l'entree secondaire), sans ejection. Le joueur ne touche a rien avec le configurateur. Meme reseau que {@link AutocraftMachineGameTests} :
 * le fournisseur B (3,1,1), tourne vers l'est, sert la machine en (4,1,1). Sans Mekanism, ces tests reussissent tout de suite.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AutocraftMekanismGameTests {
    private static final BlockPos PROVIDER = AutocraftMachineGameTests.PROVIDER_B;
    private static final BlockPos MACHINE = AutocraftMachineGameTests.MACHINE_B;
    private static final ResourceLocation SMELTER = ResourceLocation.fromNamespaceAndPath("mekanism", "energized_smelter");
    private static final ResourceLocation COMBINER = ResourceLocation.fromNamespaceAndPath("mekanism", "combiner");
    private static final ResourceLocation INFUSER = ResourceLocation.fromNamespaceAndPath("mekanism", "metallurgic_infuser");
    private static final ResourceLocation LIQUIFIER = ResourceLocation.fromNamespaceAndPath("mekanism", "nutritional_liquifier");
    private static final ResourceLocation OXIDIZER = ResourceLocation.fromNamespaceAndPath("mekanism", "chemical_oxidizer");
    private static final ResourceLocation REDSTONE = ResourceLocation.fromNamespaceAndPath("mekanism", "redstone");
    private static final ResourceLocation SULFUR_DIOXIDE = ResourceLocation.fromNamespaceAndPath("mekanism", "sulfur_dioxide");

    /** La machine de Mekanism devant le fournisseur, sa face avant tournee vers {@code front}. */
    private static void machine(GameTestHelper helper, ResourceLocation id, Direction front) {
        ChemicalDiskGameTests.mekanismBlock(helper, MACHINE, id, front);
    }

    // l'energie de la machine, remise a chaque tick d'attente : Mekanism la prend en FE par toutes ses faces
    private static void power(GameTestHelper helper) {
        IEnergyStorage energy = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(MACHINE), Direction.UP);
        if (energy != null) {
            energy.receiveEnergy(100_000, false);
        }
    }

    // ce que la machine garde encore (objets, et mB de liquide et de produits chimiques), lu par le cote null : la vue de Mekanism qui montre
    // toutes ses cases
    private static long heldInMachine(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(MACHINE);
        IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, at, null);
        IFluidHandler fluids = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, at, null);
        long count = MekanismChemicals.total(helper.getLevel(), at, null);
        for (int slot = 0; items != null && slot < items.getSlots(); slot++) {
            count += items.getStackInSlot(slot).getCount();
        }
        for (int tank = 0; fluids != null && tank < fluids.getTanks(); tank++) {
            count += fluids.getFluidInTank(tank).getAmount();
        }
        return count;
    }

    // ce que le reseau garde de cette cle : des objets, ou des mB de liquide
    private static long stock(StorageNetwork network, CraftKey key) {
        return switch (key) {
            case CraftKey.ItemKey item -> StorageGameTests.stock(network, item.stack().stack().getItem());
            case CraftKey.FluidKey fluid -> network.fluidAmount(fluid.template());
            case CraftKey.ChemicalKey chemical -> network.chemicals().getOrDefault(chemical.id(), 0L);
        };
    }

    /**
     * Le reseau, son processeur, le fournisseur B avec ce motif, les entrees au stockage et la tache lancee pour {@code amount}
     * {@code target}. La tache doit finir avec ce qu'elle demandait au stockage, la machine vide et rien par terre.
     */
    private static void launch(GameTestHelper helper, ProcessingPattern pattern, CraftKey target, long amount, ItemStack... stock) {
        launchWithChemicals(helper, pattern, target, amount, null, stock);
    }

    /** Comme le precedent, avec un disque chimique dans le lecteur (vide ou deja rempli) : le stock des produits chimiques. */
    private static void launchWithChemicals(GameTestHelper helper, ProcessingPattern pattern, CraftKey target, long amount,
                                            @Nullable ItemStack chemicalDisk, ItemStack... stock) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        if (target instanceof CraftKey.FluidKey) {
            AutocraftMachineGameTests.fluidDisk(helper); // de quoi ranger le liquide demande
        }
        if (chemicalDisk != null) {
            DiskDriveBlockEntity drive = helper.getBlockEntity(StorageGameTests.DRIVE);
            drive.disks().setStackInSlot(3, chemicalDisk);
        }
        provider(helper, PROVIDER, Direction.EAST, processingStack(pattern));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            for (ItemStack stack : stock) {
                helper.assertTrue(network.insert(stack.copy(), false).isEmpty(), "en stock : " + stack);
            }
            Launch launch = CraftingService.launch(helper.getLevel(), network, target, amount, null, null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status() + " " + launch.message().getString());
        }).thenWaitUntil(() -> {
            power(helper);
            helper.assertTrue(processor.isIdle(), "la tache n'est pas finie : " + (processor.job() == null ? "-" : processor.job().state() + " "
                    + processor.job().awaited() + " " + (processor.job().reason() == null ? "" : processor.job().reason().getString())));
        }).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(stock(network, target) == amount, amount + " " + target.name().getString() + " au stockage : " + stock(network, target));
            helper.assertTrue(heldInMachine(helper) == 0, "la machine est vide : " + heldInMachine(helper));
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    private static void launch(GameTestHelper helper, ProcessingPattern pattern, Item target, long amount, ItemStack... stock) {
        launch(helper, pattern, key(target), amount, stock);
    }

    private static ProcessingPattern sandToGlass() {
        return new ProcessingPattern(List.of(entry(Items.SAND, 1)), List.of(entry(Items.GLASS, 1)));
    }

    /**
     * Le four de Mekanism, sa face avant contre le fournisseur (une face d'entree) : le sable entre, le verre sort par la face de droite, que
     * le fournisseur ne touche pas. La tache doit pourtant finir avec le verre au stockage et le four vide.
     */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void smelterOnItsInputFace(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        machine(helper, SMELTER, Direction.WEST);
        launch(helper, sandToGlass(), Items.GLASS, 2, new ItemStack(Items.SAND, 2));
    }

    /**
     * Le four de Mekanism tourne vers le nord : sa face de droite, la sortie, touche le fournisseur. Une face de sortie ne laisse rien
     * entrer : le sable doit trouver une face d'entree.
     */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void smelterOnItsOutputFace(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        machine(helper, SMELTER, Direction.NORTH);
        launch(helper, sandToGlass(), Items.GLASS, 2, new ItemStack(Items.SAND, 2));
    }

    /**
     * Un seul fournisseur devant le four de Mekanism, et un coeur a deux coprocesseurs (P = 3) : la grappe B, car la grappe A prendrait la
     * place du fournisseur. Sans energie, le four ne cuit rien : les trois sables de la tache y entrent au premier passage, pas un seul.
     * Alimente ensuite, il rend les trois verres (environ 200 ticks chacun), et rien ne reste dans la machine ni par terre.
     */
    @GameTest(template = "empty5", timeoutTicks = 1200)
    public static void coprocessorsFillOneSmelter(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        StorageGameTests.buildNetwork(helper);
        machine(helper, SMELTER, Direction.WEST);
        provider(helper, PROVIDER, Direction.EAST, processingStack(sandToGlass()));
        CraftingCoreBlockEntity core = AutocraftCoreGameTests.core(helper, AutocraftCoreGameTests.CORE_B);
        AutocraftCoreGameTests.part(helper, AutocraftCoreGameTests.MEM_B, PikoBlocks.CRAFTING_STORAGE_1K.get());
        AutocraftCoreGameTests.part(helper, new BlockPos(2, 2, 0), PikoBlocks.CRAFTING_COPROCESSOR.get());
        AutocraftCoreGameTests.part(helper, new BlockPos(2, 2, 2), PikoBlocks.CRAFTING_COPROCESSOR.get());
        CraftingJob[] job = new CraftingJob[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(core.coprocessors() == 2, "deux coprocesseurs : " + core.coprocessors());
            helper.assertTrue(live(helper).insert(new ItemStack(Items.SAND, 3), false).isEmpty(), "3 sables en stock");
            job[0] = AutocraftCoreGameTests.launchOn(helper, Items.GLASS, 3, AutocraftCoreGameTests.CORE_B);
        }).thenWaitUntil(() -> helper.assertTrue(job[0] != null && job[0].doneOps() > 0, "le premier passage n'a rien lance")).thenExecute(() -> {
            helper.assertTrue(job[0].doneOps() == 3, "trois operations au premier passage : " + job[0].doneOps());
            helper.assertTrue(heldInMachine(helper) == 3, "trois sables dans le four, pas un : " + heldInMachine(helper));
        }).thenWaitUntil(() -> {
            power(helper);
            helper.assertTrue(core.isIdle(), "la tache n'est pas finie : " + job[0].state() + " " + job[0].awaited());
        }).thenExecute(() -> {
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.GLASS) == 3, "3 verres au stockage : " + StorageGameTests.stock(live(helper), Items.GLASS));
            helper.assertTrue(heldInMachine(helper) == 0, "la machine est vide : " + heldInMachine(helper));
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /**
     * Le combineur : un silex dans l'entree principale et une pierre dans l'entree secondaire, que Mekanism n'ouvre que par le dessous.
     * Les deux entrees doivent partir ensemble, et le gravier revenir.
     */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void combinerFillsBothInputs(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        machine(helper, COMBINER, Direction.WEST);
        launch(helper, new ProcessingPattern(List.of(entry(Items.FLINT, 1), entry(Items.COBBLESTONE, 1)), List.of(entry(Items.GRAVEL, 1))),
                Items.GRAVEL, 2, new ItemStack(Items.FLINT, 2), new ItemStack(Items.COBBLESTONE, 2));
    }

    /**
     * Le four de Mekanism tourne vers l'est : son dos, la face de l'energie, touche le fournisseur et n'ouvre aucune case. La machine est
     * pourtant servie par ses autres faces.
     */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void smelterFromItsBack(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        machine(helper, SMELTER, Direction.EAST);
        launch(helper, sandToGlass(), Items.GLASS, 2, new ItemStack(Items.SAND, 2));
    }

    /**
     * L'infuseur metallurgique, avec un motif grave a la main : un lingot de cuivre et une poudre de redstone. La redstone va dans la case
     * d'infusion (ouverte par le dessous), que Mekanism change en infusion de redstone ; l'alliage infuse revient.
     */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void infuserTakesRedstoneByHand(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        machine(helper, INFUSER, Direction.WEST);
        Item alloy = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mekanism", "alloy_infused"));
        launch(helper, new ProcessingPattern(List.of(entry(Items.COPPER_INGOT, 1), entry(Items.REDSTONE, 1)), List.of(entry(alloy, 1))), alloy, 2,
                new ItemStack(Items.COPPER_INGOT, 2), new ItemStack(Items.REDSTONE, 2));
    }

    /**
     * Le liquefacteur nutritionnel : un pain devient 250 mB de pate nutritive (5 points de faim, 50 mB chacun), que Mekanism rend par la face
     * de droite. Le liquide revient au stockage par cette face.
     */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void liquifierGivesPaste(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        machine(helper, LIQUIFIER, Direction.WEST);
        Fluid paste = BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath("mekanism", "nutritional_paste"));
        launch(helper, new ProcessingPattern(List.of(entry(Items.BREAD, 1)), List.of(entry(paste, 250))), CraftKey.of(new FluidStack(paste, 1)),
                500, new ItemStack(Items.BREAD, 2));
    }

    /**
     * L'infuseur metallurgique avec un motif chimique : un lingot de cuivre et 10 mB d'infusion de redstone, pris au disque chimique. Le produit
     * entre par une face qui ouvre le reservoir d'infusion, et l'alliage infuse revient ; il ne reste rien de la redstone.
     */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void infuserTakesTheRedstoneChemical(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        machine(helper, INFUSER, Direction.WEST);
        Item alloy = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mekanism", "alloy_infused"));
        ProcessingPattern pattern = new ProcessingPattern(List.of(entry(Items.COPPER_INGOT, 1), chemicalEntry(REDSTONE, 10)),
                List.of(entry(alloy, 1)));
        launchWithChemicals(helper, pattern, key(alloy), 2, ChemicalDiskGameTests.chemicalDisk(helper, REDSTONE, 20), new ItemStack(Items.COPPER_INGOT, 2));
    }

    /**
     * L'oxydeur chimique : une poudre de soufre donne 100 mB de dioxyde de soufre, un produit chimique que le fournisseur tire de la machine
     * vers le disque chimique.
     */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void oxidizerGivesSulfurDioxide(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        machine(helper, OXIDIZER, Direction.WEST);
        Item sulfur = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mekanism", "dust_sulfur"));
        ProcessingPattern pattern = new ProcessingPattern(List.of(entry(sulfur, 1)), List.of(chemicalEntry(SULFUR_DIOXIDE, 100)));
        launchWithChemicals(helper, pattern, CraftKey.chemical(SULFUR_DIOXIDE), 200, ChemicalDiskGameTests.chemicalDisk(helper, SULFUR_DIOXIDE, 0),
                new ItemStack(sulfur, 2));
    }

    private static CraftingMemory.Contents.Entry chemicalEntry(ResourceLocation id, long amount) {
        return new CraftingMemory.Contents.Entry(CraftKey.chemical(id), amount);
    }
}
