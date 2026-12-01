package fr.pikofarm.registry;

import fr.piko.api.machine.PikoMachines;
import fr.pikofarm.PikoFarm;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class FarmBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PikoFarm.MOD_ID);

    public static final DeferredBlock<fr.pikofarm.machine.FarmModularMachineBlock> DISINTEGRATOR = modularMachine("disintegrator", FarmBlockEntities.DISINTEGRATOR);
    public static final DeferredBlock<fr.pikofarm.machine.FarmModularMachineBlock> SPECTROMETER = modularMachine("spectrometer", FarmBlockEntities.SPECTROMETER);
    public static final DeferredBlock<fr.pikofarm.machine.FarmModularMachineBlock> SYNTHESIZER = modularMachine("synthesizer", FarmBlockEntities.SYNTHESIZER);
    /** Le le generateur de catalyseurs et le recycleur. */
    public static final DeferredBlock<fr.pikofarm.machine.FarmModularMachineBlock> CATALYST_GENERATOR = modularMachine("catalyst_generator",
            FarmBlockEntities.CATALYST_GENERATOR);
    public static final DeferredBlock<fr.pikofarm.machine.FarmModularMachineBlock> RECYCLER = modularMachine("recycler", FarmBlockEntities.RECYCLER);
    /** Le sequenceur d'ADN. */
    public static final DeferredBlock<fr.pikofarm.machine.FarmModularMachineBlock> SEQUENCER = modularMachine("sequencer", FarmBlockEntities.SEQUENCER);
    public static final DeferredBlock<fr.pikofarm.machine.FarmNetworkMachineBlock> RESEARCH_COMPUTER = networkMachine("research_computer",
            FarmBlockEntities.RESEARCH_COMPUTER);
    public static final DeferredBlock<fr.pikofarm.machine.FarmNetworkMachineBlock> DNA_SERVER = networkMachine("dna_server",
            FarmBlockEntities.DNA_SERVER);

    /** Les coeurs de machine, un par palier, la vitre de confinement et le controleur de la chambre de fusion. */
    public static final DeferredBlock<fr.pikofarm.machine.chamber.MachineCoreBlock> COPPER_MACHINE_CORE = core("copper_machine_core",
            fr.piko.api.machine.MachineTier.BASE);
    public static final DeferredBlock<fr.pikofarm.machine.chamber.MachineCoreBlock> STEEL_MACHINE_CORE = core("steel_machine_core",
            fr.piko.api.machine.MachineTier.ADVANCED);
    public static final DeferredBlock<fr.pikofarm.machine.chamber.MachineCoreBlock> COSMIC_MACHINE_CORE = core("cosmic_machine_core",
            fr.piko.api.machine.MachineTier.ELITE);
    public static final DeferredBlock<fr.pikofarm.machine.chamber.MachineCoreBlock> STELLAR_MACHINE_CORE = core("stellar_machine_core",
            fr.piko.api.machine.MachineTier.ULTIMATE);
    public static final DeferredBlock<fr.pikofarm.machine.chamber.ContainmentGlassBlock> CONTAINMENT_GLASS = containmentGlass();
    public static final DeferredBlock<fr.pikofarm.machine.chamber.FusionChamberBlock> FUSION_CHAMBER = fusionChamber();
    public static final DeferredBlock<fr.pikofarm.machine.fabricator.PikoFabricatorBlock> PIKO_FABRICATOR = pikoFabricator();
    public static final DeferredBlock<fr.pikofarm.machine.factory.UniversalFactoryBlock> UNIVERSAL_FACTORY = universalFactory();
    public static final DeferredBlock<fr.pikofarm.machine.factory.UniversalFactoryCasingBlock> UNIVERSAL_FACTORY_CASING = universalFactoryCasing();
    public static final DeferredBlock<fr.pikofarm.reactor.ReactorStabilizerBlock> REACTOR_STABILIZER = stabilizer("reactor_stabilizer",
            fr.pikofarm.reactor.ReactorStabilizerBlock::new);
    public static final DeferredBlock<fr.pikofarm.reactor.CooledStabilizerBlock> COOLED_REACTOR_STABILIZER = stabilizer("cooled_reactor_stabilizer",
            fr.pikofarm.reactor.CooledStabilizerBlock::new);

    /** La baie a modules : collee a une machine, elle porte ses modules (ModuleItem). */
    public static final DeferredBlock<fr.pikofarm.machine.module.ModuleBayBlock> MODULE_BAY = moduleBay();

    private FarmBlocks() {}

    /** Une machine qui prend des modules : elle ouvre une prise sur chaque face ou un module relie la touche. */
    static DeferredBlock<fr.pikofarm.machine.FarmModularMachineBlock> modularMachine(String name,
            java.util.function.Supplier<? extends net.minecraft.world.level.block.entity.BlockEntityType<? extends fr.piko.api.machine.PikoBlockEntity>> type) {
        DeferredBlock<fr.pikofarm.machine.FarmModularMachineBlock> block = BLOCKS.register(name,
                () -> new fr.pikofarm.machine.FarmModularMachineBlock(PikoMachines.properties(), type));
        FarmItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    static DeferredBlock<fr.pikofarm.machine.FarmNetworkMachineBlock> networkMachine(String name,
            java.util.function.Supplier<? extends net.minecraft.world.level.block.entity.BlockEntityType<? extends fr.piko.api.machine.PikoBlockEntity>> type) {
        DeferredBlock<fr.pikofarm.machine.FarmNetworkMachineBlock> block = BLOCKS.register(name,
                () -> new fr.pikofarm.machine.FarmNetworkMachineBlock(PikoMachines.properties(), type));
        FarmItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    private static BlockBehaviour.Properties moduleProperties() {
        return BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK)
                .strength(2.0F, 6.0F).noOcclusion().requiresCorrectToolForDrops();
    }

    private static DeferredBlock<fr.pikofarm.machine.module.ModuleBayBlock> moduleBay() {
        DeferredBlock<fr.pikofarm.machine.module.ModuleBayBlock> block = BLOCKS.register("module_bay",
                () -> new fr.pikofarm.machine.module.ModuleBayBlock(FarmModules.BAY.getKey(), moduleProperties().dynamicShape()));
        FarmItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    private static DeferredBlock<fr.pikofarm.machine.chamber.MachineCoreBlock> core(String name, fr.piko.api.machine.MachineTier tier) {
        DeferredBlock<fr.pikofarm.machine.chamber.MachineCoreBlock> block = BLOCKS.register(name,
                () -> new fr.pikofarm.machine.chamber.MachineCoreBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK)
                        .strength(5.0F, 6.0F).requiresCorrectToolForDrops(), tier));
        FarmItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    private static DeferredBlock<fr.pikofarm.machine.chamber.ContainmentGlassBlock> containmentGlass() {
        DeferredBlock<fr.pikofarm.machine.chamber.ContainmentGlassBlock> block = BLOCKS.register("containment_glass",
                () -> new fr.pikofarm.machine.chamber.ContainmentGlassBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.GLASS)
                        .strength(1.5F, 6.0F).requiresCorrectToolForDrops()));
        FarmItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    private static DeferredBlock<fr.pikofarm.machine.chamber.FusionChamberBlock> fusionChamber() {
        DeferredBlock<fr.pikofarm.machine.chamber.FusionChamberBlock> block = BLOCKS.register("fusion_chamber",
                () -> new fr.pikofarm.machine.chamber.FusionChamberBlock(PikoMachines.properties(), FarmBlockEntities.FUSION_CHAMBER));
        FarmItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    private static DeferredBlock<fr.pikofarm.machine.fabricator.PikoFabricatorBlock> pikoFabricator() {
        DeferredBlock<fr.pikofarm.machine.fabricator.PikoFabricatorBlock> block = BLOCKS.register("piko_fabricator",
                () -> new fr.pikofarm.machine.fabricator.PikoFabricatorBlock(PikoMachines.properties(), FarmBlockEntities.PIKO_FABRICATOR));
        FarmItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    private static DeferredBlock<fr.pikofarm.machine.factory.UniversalFactoryBlock> universalFactory() {
        DeferredBlock<fr.pikofarm.machine.factory.UniversalFactoryBlock> block = BLOCKS.register("universal_factory",
                () -> new fr.pikofarm.machine.factory.UniversalFactoryBlock(PikoMachines.properties(), FarmBlockEntities.UNIVERSAL_FACTORY));
        FarmItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    /** Le boitier de l'usine universelle : la solidite d'un bloc de fer. */
    private static DeferredBlock<fr.pikofarm.machine.factory.UniversalFactoryCasingBlock> universalFactoryCasing() {
        DeferredBlock<fr.pikofarm.machine.factory.UniversalFactoryCasingBlock> block = BLOCKS.register("universal_factory_casing",
                () -> new fr.pikofarm.machine.factory.UniversalFactoryCasingBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK)
                        .strength(5.0F, 6.0F).requiresCorrectToolForDrops()));
        FarmItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    /** Les stabilisateurs du Reacteur Stellaire : la solidite d'un boitier de reacteur. */
    private static <B extends Block> DeferredBlock<B> stabilizer(String name, java.util.function.Function<BlockBehaviour.Properties, B> factory) {
        DeferredBlock<B> block = BLOCKS.register(name, () -> factory.apply(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK)
                .strength(5.0F, 6.0F).requiresCorrectToolForDrops()));
        FarmItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    /** Pour les listes de blocs (etiquettes, butin, modeles). */
    public static java.util.List<Block> all() {
        return BLOCKS.getEntries().stream().map(h -> (Block) h.get()).toList();
    }
}
