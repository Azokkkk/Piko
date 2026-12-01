package fr.pikofarm.registry;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaDiskContents;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FarmComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, PikoFarm.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Dna>> DNA = COMPONENTS.registerComponentType("dna",
            builder -> builder.persistent(Dna.CODEC).networkSynchronized(Dna.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DnaDiskContents>> DNA_DISK =
            COMPONENTS.registerComponentType("dna_disk",
                    builder -> builder.persistent(DnaDiskContents.CODEC).networkSynchronized(DnaDiskContents.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<fr.pikofarm.research.ResearchState>> RESEARCH =
            COMPONENTS.registerComponentType("research", builder -> builder.persistent(fr.pikofarm.research.ResearchState.CODEC)
                    .networkSynchronized(fr.pikofarm.research.ResearchState.STREAM_CODEC));

    /** Les donnees de recherche d'un ordinateur casse, rendues quand il est repose. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> RESEARCH_DATA =
            COMPONENTS.registerComponentType("research_data", builder -> builder.persistent(com.mojang.serialization.Codec.LONG)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG));

    /** Le mode d'un module redstone : marche, arret ou impulsion. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<fr.pikofarm.logic.RedstoneMode>> REDSTONE_MODE =
            COMPONENTS.registerComponentType("redstone_mode", builder -> builder.persistent(fr.pikofarm.logic.RedstoneMode.CODEC)
                    .networkSynchronized(fr.pikofarm.logic.RedstoneMode.STREAM_CODEC));

    private FarmComponents() {}
}
