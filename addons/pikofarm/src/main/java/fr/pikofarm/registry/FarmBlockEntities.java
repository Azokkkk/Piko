package fr.pikofarm.registry;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.machine.disintegrator.DisintegratorBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FarmBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PikoFarm.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DisintegratorBlockEntity>> DISINTEGRATOR =
            BLOCK_ENTITIES.register("disintegrator", () -> BlockEntityType.Builder.of(DisintegratorBlockEntity::new,
                    FarmBlocks.DISINTEGRATOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.pikofarm.machine.computer.ResearchComputerBlockEntity>>
            RESEARCH_COMPUTER = BLOCK_ENTITIES.register("research_computer", () -> BlockEntityType.Builder.of(
                    fr.pikofarm.machine.computer.ResearchComputerBlockEntity::new, FarmBlocks.RESEARCH_COMPUTER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.pikofarm.machine.server.DnaServerBlockEntity>> DNA_SERVER =
            BLOCK_ENTITIES.register("dna_server", () -> BlockEntityType.Builder.of(fr.pikofarm.machine.server.DnaServerBlockEntity::new,
                    FarmBlocks.DNA_SERVER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.pikofarm.machine.spectrometer.SpectrometerBlockEntity>> SPECTROMETER =
            BLOCK_ENTITIES.register("spectrometer", () -> BlockEntityType.Builder.of(fr.pikofarm.machine.spectrometer.SpectrometerBlockEntity::new,
                    FarmBlocks.SPECTROMETER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.pikofarm.machine.synthesizer.SynthesizerBlockEntity>> SYNTHESIZER =
            BLOCK_ENTITIES.register("synthesizer", () -> BlockEntityType.Builder.of(fr.pikofarm.machine.synthesizer.SynthesizerBlockEntity::new,
                    FarmBlocks.SYNTHESIZER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.pikofarm.machine.module.ModuleBayBlockEntity>> MODULE_BAY =
            BLOCK_ENTITIES.register("module_bay", () -> BlockEntityType.Builder.of(fr.pikofarm.machine.module.ModuleBayBlockEntity::new,
                    FarmBlocks.MODULE_BAY.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.pikofarm.machine.generator.CatalystGeneratorBlockEntity>>
            CATALYST_GENERATOR = BLOCK_ENTITIES.register("catalyst_generator", () -> BlockEntityType.Builder.of(
                    fr.pikofarm.machine.generator.CatalystGeneratorBlockEntity::new, FarmBlocks.CATALYST_GENERATOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.pikofarm.machine.recycler.RecyclerBlockEntity>> RECYCLER =
            BLOCK_ENTITIES.register("recycler", () -> BlockEntityType.Builder.of(fr.pikofarm.machine.recycler.RecyclerBlockEntity::new,
                    FarmBlocks.RECYCLER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.pikofarm.machine.sequencer.SequencerBlockEntity>> SEQUENCER =
            BLOCK_ENTITIES.register("sequencer", () -> BlockEntityType.Builder.of(fr.pikofarm.machine.sequencer.SequencerBlockEntity::new,
                    FarmBlocks.SEQUENCER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.pikofarm.machine.chamber.FusionChamberBlockEntity>> FUSION_CHAMBER =
            BLOCK_ENTITIES.register("fusion_chamber", () -> BlockEntityType.Builder.of(fr.pikofarm.machine.chamber.FusionChamberBlockEntity::new,
                    FarmBlocks.FUSION_CHAMBER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.pikofarm.machine.fabricator.PikoFabricatorBlockEntity>> PIKO_FABRICATOR =
            BLOCK_ENTITIES.register("piko_fabricator", () -> BlockEntityType.Builder.of(fr.pikofarm.machine.fabricator.PikoFabricatorBlockEntity::new,
                    FarmBlocks.PIKO_FABRICATOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.pikofarm.machine.factory.UniversalFactoryBlockEntity>> UNIVERSAL_FACTORY =
            BLOCK_ENTITIES.register("universal_factory", () -> BlockEntityType.Builder.of(fr.pikofarm.machine.factory.UniversalFactoryBlockEntity::new,
                    FarmBlocks.UNIVERSAL_FACTORY.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.pikofarm.reactor.CooledStabilizerBlockEntity>> COOLED_REACTOR_STABILIZER =
            BLOCK_ENTITIES.register("cooled_reactor_stabilizer", () -> BlockEntityType.Builder.of(fr.pikofarm.reactor.CooledStabilizerBlockEntity::new,
                    FarmBlocks.COOLED_REACTOR_STABILIZER.get()).build(null));

    private FarmBlockEntities() {}
}
