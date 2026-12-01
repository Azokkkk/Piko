package fr.piko.compat.create;

import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem;
import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoCreativeTabs;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Blocs et objets Piko qui n'existent que si Create est installe. */
public final class PikoCreateContent {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Piko.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Piko.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Piko.MOD_ID);

    /** Impact de stress de la dynamo, en unites de stress par tr/min. */
    public static final double DYNAMO_STRESS_IMPACT = 8.0;
    /** Capacite de stress du moteur par tr/min (256 su a 128 tr/min). */
    public static final double MOTOR_STRESS_CAPACITY = 2.0;

    public static final DeferredBlock<KineticDynamoBlock> KINETIC_DYNAMO = BLOCKS.register("kinetic_dynamo",
            () -> new KineticDynamoBlock(PikoBlocks.machineProperties().noOcclusion()));
    public static final DeferredBlock<ElectricMotorBlock> ELECTRIC_MOTOR = BLOCKS.register("electric_motor",
            () -> new ElectricMotorBlock(PikoBlocks.machineProperties().noOcclusion()));

    public static final DeferredItem<BlockItem> KINETIC_DYNAMO_ITEM = ITEMS.registerSimpleBlockItem(KINETIC_DYNAMO);
    public static final DeferredItem<BlockItem> ELECTRIC_MOTOR_ITEM = ITEMS.registerSimpleBlockItem(ELECTRIC_MOTOR);
    public static final DeferredItem<SequencedAssemblyItem> INCOMPLETE_ADVANCED_CIRCUIT = ITEMS.register("incomplete_advanced_circuit",
            () -> new SequencedAssemblyItem(new Item.Properties()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<KineticDynamoBlockEntity>> KINETIC_DYNAMO_BE =
            BLOCK_ENTITIES.register("kinetic_dynamo", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new KineticDynamoBlockEntity(PikoCreateContent.KINETIC_DYNAMO_BE.get(), pos, state),
                    KINETIC_DYNAMO.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ElectricMotorBlockEntity>> ELECTRIC_MOTOR_BE =
            BLOCK_ENTITIES.register("electric_motor", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new ElectricMotorBlockEntity(PikoCreateContent.ELECTRIC_MOTOR_BE.get(), pos, state),
                    ELECTRIC_MOTOR.get()).build(null));

    private PikoCreateContent() {}

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(PikoCreateContent::commonSetup);
        modBus.addListener(PikoCreateContent::registerCapabilities);
        modBus.addListener(PikoCreateContent::fillCreativeTab);
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            BlockStressValues.IMPACTS.register(KINETIC_DYNAMO.get(), () -> DYNAMO_STRESS_IMPACT);
            BlockStressValues.CAPACITIES.register(ELECTRIC_MOTOR.get(), () -> MOTOR_STRESS_CAPACITY);
            BlockStressValues.RPM.register(ELECTRIC_MOTOR.get(), new BlockStressValues.GeneratedRpm(ElectricMotorBlockEntity.RPM, false));
        });
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, KINETIC_DYNAMO_BE.get(),
                (be, side) -> side == be.shaftSide() ? null : be.output());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ELECTRIC_MOTOR_BE.get(),
                (be, side) -> side == be.shaftSide() ? null : be.energy());
    }

    private static void fillCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(PikoCreativeTabs.MAIN.getKey())) {
            event.accept(KINETIC_DYNAMO_ITEM.get());
            event.accept(ELECTRIC_MOTOR_ITEM.get());
        }
    }

    public static Direction shaftSide(net.minecraft.world.level.block.state.BlockState state) {
        return state.getValue(KineticDynamoBlock.FACING);
    }
}
