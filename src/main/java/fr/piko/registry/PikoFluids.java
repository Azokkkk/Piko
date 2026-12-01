package fr.piko.registry;

import fr.piko.Piko;
import fr.piko.fluid.PikoFluid;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Les 14 liquides de Piko : type, source, ecoulement, bloc liquide et seau. */
public final class PikoFluids {
    public static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, Piko.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, Piko.MOD_ID);

    /** Tout ce qui est enregistre pour un liquide. */
    /** {@code block} et {@code bucket} sont null pour un gaz. */
    public record Entry(PikoFluid fluid, DeferredHolder<FluidType, FluidType> type, DeferredHolder<Fluid, FlowingFluid> source,
                        DeferredHolder<Fluid, FlowingFluid> flowing, @javax.annotation.Nullable DeferredBlock<LiquidBlock> block,
                        @javax.annotation.Nullable DeferredItem<BucketItem> bucket) {
        public FluidStack stack(int amount) {
            return new FluidStack(source.get(), amount);
        }
    }

    private static final Map<PikoFluid, Entry> ENTRIES = new EnumMap<>(PikoFluid.class);

    static {
        for (PikoFluid fluid : PikoFluid.values()) {
            ENTRIES.put(fluid, create(fluid));
        }
    }

    private PikoFluids() {}

    public static Entry get(PikoFluid fluid) {
        return ENTRIES.get(fluid);
    }

    /** Le liquide Piko d'une pile de liquide, ou null. */
    public static PikoFluid of(FluidStack stack) {
        return of(stack.getFluid());
    }

    /** Le liquide Piko d'un liquide (source ou ecoulement), ou null. */
    @javax.annotation.Nullable
    public static PikoFluid of(Fluid fluid) {
        for (Entry entry : ENTRIES.values()) {
            if (fluid.isSame(entry.source().get())) {
                return entry.fluid();
            }
        }
        return null;
    }

    /**
     * Les caracteristiques d'un liquide : celles de la carte piko:fluid_traits, sinon celles de l'enumeration pour un liquide de Piko
     * (un datapack qui retire une entree ne vide pas une bonbonne), sinon null.
     */
    @javax.annotation.Nullable
    public static fr.piko.api.fluid.FluidTraits traits(Fluid fluid) {
        fr.piko.api.fluid.FluidTraits traits = fr.piko.api.fluid.FluidTraits.of(fluid);
        if (traits != null) {
            return traits;
        }
        PikoFluid piko = of(fluid);
        return piko == null ? null : piko.traits();
    }

    /** Vrai si la pile est un gaz : un gaz de Piko, ou un liquide que la carte piko:fluid_traits dit gaz. */
    public static boolean isGas(FluidStack stack) {
        fr.piko.api.fluid.FluidTraits traits = traits(stack.getFluid());
        return traits != null && traits.gas();
    }

    public static Iterable<Entry> entries() {
        return ENTRIES.values();
    }

    @SuppressWarnings("unchecked")
    private static Entry create(PikoFluid fluid) {
        String id = fluid.id();
        DeferredHolder<FluidType, FluidType> type = TYPES.register(id, () -> new FluidType(FluidType.Properties.create()
                .descriptionId("fluid_type.piko." + id).lightLevel(fluid.light())
                .density(fluid.gas() ? -1000 : fluid.molten() ? 3000 : 1000).viscosity(fluid.gas() ? 200 : fluid.molten() ? 6000 : 1000)
                .temperature(fluid.molten() ? fluid.celsius() + 273 : 300).canDrown(true).canSwim(!fluid.molten())
                .sound(SoundActions.BUCKET_FILL, fluid.molten() ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY, fluid.molten() ? SoundEvents.BUCKET_EMPTY_LAVA : SoundEvents.BUCKET_EMPTY)));
        // Proprietes partagees, construites a la premiere utilisation (elles referencent source, ecoulement, bloc et seau)
        BaseFlowingFluid.Properties[] properties = new BaseFlowingFluid.Properties[1];
        DeferredHolder<Fluid, FlowingFluid>[] source = new DeferredHolder[1];
        DeferredHolder<Fluid, FlowingFluid>[] flowing = new DeferredHolder[1];
        DeferredBlock<LiquidBlock>[] block = new DeferredBlock[1];
        DeferredItem<BucketItem>[] bucket = new DeferredItem[1];
        java.util.function.Supplier<BaseFlowingFluid.Properties> props = () -> {
            if (properties[0] == null) {
                properties[0] = new BaseFlowingFluid.Properties(type, source[0], flowing[0]).slopeFindDistance(fluid.molten() ? 2 : 4)
                        .levelDecreasePerBlock(fluid.molten() ? 2 : 1).tickRate(fluid.molten() ? 30 : 5);
                if (!fluid.gas()) {
                    properties[0].bucket(bucket[0]).block(block[0]);
                }
            }
            return properties[0];
        };
        source[0] = FLUIDS.<FlowingFluid>register(id, () -> new BaseFlowingFluid.Source(props.get()));
        flowing[0] = FLUIDS.<FlowingFluid>register("flowing_" + id, () -> new BaseFlowingFluid.Flowing(props.get()));
        if (fluid.gas()) {
            return new Entry(fluid, type, source[0], flowing[0], null, null);
        }
        block[0] = PikoBlocks.BLOCKS.register(id, () -> new LiquidBlock(source[0].get(),
                BlockBehaviour.Properties.ofFullCopy(fluid.molten() ? Blocks.LAVA : Blocks.WATER).lightLevel(state -> fluid.light())));
        bucket[0] = PikoItems.ITEMS.register(id + "_bucket", () -> new BucketItem(source[0].get(),
                new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
        return new Entry(fluid, type, source[0], flowing[0], block[0], bucket[0]);
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        FLUIDS.register(modBus);
    }

    /** Etat de liquide source pour poser un bloc (tests, structures). */
    public static FluidState source(PikoFluid fluid) {
        return get(fluid).source().get().defaultFluidState();
    }
}
