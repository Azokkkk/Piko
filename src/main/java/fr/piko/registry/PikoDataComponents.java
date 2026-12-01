package fr.piko.registry;

import fr.piko.tool.Infusions;
import com.mojang.serialization.Codec;
import fr.piko.Piko;
import fr.piko.armor.NovaModules;
import fr.piko.storage.DiskContents;
import net.minecraft.core.component.DataComponentType;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PikoDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Piko.MOD_ID);

    /** Energie FE stockee dans un objet (bloc demonte, batterie, armure). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ENERGY = COMPONENTS.registerComponentType(
            "energy", builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    /** Reglage des faces d'une batterie demontee (entree, sortie, les deux, rien), rangees par face relative a l'avant. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<fr.piko.energy.FaceConfig>> ENERGY_FACES =
            COMPONENTS.registerComponentType("energy_faces", builder -> builder.persistent(fr.piko.energy.FaceConfig.CODEC)
                    .networkSynchronized(fr.piko.energy.FaceConfig.STREAM_CODEC));
    /** Ancien contenu d'un disque de liquides, porte par l'objet : lu une derniere fois pour etre converti (voir DiskStore). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<fr.piko.storage.FluidDiskContents>> FLUID_DISK_CONTENTS =
            COMPONENTS.registerComponentType("fluid_disk_contents", builder -> builder.persistent(fr.piko.storage.FluidDiskContents.CODEC)
                    .networkSynchronized(fr.piko.storage.FluidDiskContents.STREAM_CODEC));
    /** Batterie portable allumee (elle recharge l'inventaire). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> ACTIVE = COMPONENTS.registerComponentType(
            "active", builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /** Modules installes sur une piece d'armure Nova. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<NovaModules>> MODULES = COMPONENTS.registerComponentType(
            "modules", builder -> builder.persistent(NovaModules.CODEC).networkSynchronized(NovaModules.STREAM_CODEC));

    /** Contenu d'un disque de donnees. */
    /** Ancien contenu d'un disque, porte par l'objet : lu une derniere fois pour etre converti (voir DiskStore). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DiskContents>> DISK_CONTENTS = COMPONENTS.registerComponentType(
            "disk_contents", builder -> builder.persistent(DiskContents.CODEC).networkSynchronized(DiskContents.STREAM_CODEC));
    /** Identifiant d'un disque : son contenu est dans les donnees du monde, sous ce nom. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.UUID>> DISK_ID = COMPONENTS.registerComponentType(
            "disk_id", builder -> builder.persistent(net.minecraft.core.UUIDUtil.CODEC).networkSynchronized(net.minecraft.core.UUIDUtil.STREAM_CODEC));
    /** Totaux d'un disque d'objets, pour l'infobulle et la jauge. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<fr.piko.storage.DiskSummary>> DISK_SUMMARY =
            COMPONENTS.registerComponentType("disk_summary", builder -> builder.persistent(fr.piko.storage.DiskSummary.CODEC)
                    .networkSynchronized(fr.piko.storage.DiskSummary.STREAM_CODEC));
    /** Totaux d'un disque de liquides, et ses premiers liquides. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<fr.piko.storage.DiskSummary.Fluids>> FLUID_DISK_SUMMARY =
            COMPONENTS.registerComponentType("fluid_disk_summary", builder -> builder.persistent(fr.piko.storage.DiskSummary.Fluids.CODEC)
                    .networkSynchronized(fr.piko.storage.DiskSummary.Fluids.STREAM_CODEC));

    /** L'objet choisi d'un disque massif (absent : il n'accepte rien). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<fr.piko.storage.BulkDiskItem.Choice>> BULK_ITEM =
            COMPONENTS.registerComponentType("bulk_item", builder -> builder.persistent(fr.piko.storage.BulkDiskItem.Choice.CODEC)
                    .networkSynchronized(fr.piko.storage.BulkDiskItem.Choice.STREAM_CODEC));
    /** L'objet que garde un disque massif, pour son infobulle (le contenu lui-meme est dans les donnees du monde). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<fr.piko.storage.BulkDiskItem.Choice>> BULK_CONTENT =
            COMPONENTS.registerComponentType("bulk_content", builder -> builder.persistent(fr.piko.storage.BulkDiskItem.Choice.CODEC)
                    .networkSynchronized(fr.piko.storage.BulkDiskItem.Choice.STREAM_CODEC));

    /** Liquide garde par un reservoir demonte. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>> FLUID = COMPONENTS.registerComponentType(
            "fluid", builder -> builder.persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC));

    /**
     * Marque une piece Nova montee a l'abyssium : elle prend les valeurs de l'abyssium et entre dans la Garde de l'abime.
     * Un composant a lui, pas {@link #TOOL_TIER} : avec lui, {@code StellarArmorStats.refresh} traiterait la Nova comme une piece stellaire.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.util.Unit>> ABYSSAL = COMPONENTS.registerComponentType(
            "abyssal", builder -> builder.persistent(net.minecraft.util.Unit.CODEC)
                    .networkSynchronized(net.minecraft.network.codec.StreamCodec.unit(net.minecraft.util.Unit.INSTANCE)));

    /**
     * Palier d'un outil Piko ou d'une piece d'armure stellaire, par son identifiant (piko:stellarite ... piko:abyssium). Les objets d'avant
     * l'API 0.12.0 rangeaient le rang : il se lit par la table figee de fr.piko.api.tool.PikoToolTiers. Un identifiant inconnu est garde.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.resources.ResourceLocation>> TOOL_TIER =
            COMPONENTS.registerComponentType("tool_tier", builder -> builder.persistent(fr.piko.api.tool.PikoToolTiers.CODEC)
                    .networkSynchronized(net.minecraft.resources.ResourceLocation.STREAM_CODEC));

    /**
     * La relique posee sur une epee en abyssium, par son identifiant (piko:nova). Un identifiant inconnu (autre version du mod) est garde
     * tel quel ; une epee sans composant n'a pas de relique.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.resources.ResourceLocation>> RELIC =
            COMPONENTS.registerComponentType("relic", builder -> builder.persistent(net.minecraft.resources.ResourceLocation.CODEC)
                    .networkSynchronized(net.minecraft.resources.ResourceLocation.STREAM_CODEC));

    /** Impregnations d'un outil Piko. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Infusions>> INFUSIONS = COMPONENTS.registerComponentType(
            "infusions", builder -> builder.persistent(Infusions.CODEC).networkSynchronized(Infusions.STREAM_CODEC));
    /**
     * La devoration (le Devoreur d'etoiles) : l'heure de jeu ou elle finit ; jusque-la, les impregnations de l'objet ne jouent plus
     * ({@code fr.piko.tool.Devouring}). Jamais sauvee (sans codec de sauvegarde : aucun objet sauve ne change, un redemarrage l'efface), mais
     * envoyee au client pour l'infobulle.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> DEVOURED = COMPONENTS.registerComponentType(
            "devoured", builder -> builder.networkSynchronized(ByteBufCodecs.VAR_LONG));

    /**
     * Ce que cherche un astrolabe (absent : le sanctuaire) : l'identifiant d'une cible du registre, connue ou non. Celles de Piko
     * s'ecrivent sans espace de noms, comme avant le lot A7d.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.resources.ResourceLocation>> ASTROLABE_TARGET =
            COMPONENTS.registerComponentType("astrolabe_target", builder -> builder.persistent(fr.piko.stellaria.AstrolabeTargetCodec.CODEC)
                    .networkSynchronized(net.minecraft.resources.ResourceLocation.STREAM_CODEC));

    /** Ordinateur central auquel un terminal sans fil est relie. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.core.GlobalPos>> WIRELESS_LINK =
            COMPONENTS.registerComponentType("wireless_link", builder -> builder.persistent(net.minecraft.core.GlobalPos.CODEC)
                    .networkSynchronized(net.minecraft.core.GlobalPos.STREAM_CODEC));
    /**
     * La carte de portee posee dans un terminal sans fil ({@link fr.piko.storage.WirelessReach}) : 1, portee illimitee dans la dimension de
     * l'ordinateur central ; 2, interdimensionnelle. Absent : la portee des sources seules (ordinateur central et points d'acces).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> WIRELESS_RANGE_CARD =
            COMPONENTS.registerComponentType("wireless_range_card", builder -> builder.persistent(Codec.intRange(1, 2))
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Teleporteur enregistre sur une carte de teleportation, en attente d'etre relie a un second. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.core.GlobalPos>> TELEPORT_LINK =
            COMPONENTS.registerComponentType("teleport_link", builder -> builder.persistent(net.minecraft.core.GlobalPos.CODEC)
                    .networkSynchronized(net.minecraft.core.GlobalPos.STREAM_CODEC));

    /** Reglage d'un filtre Piko (l'ancien filtre de tuyau : meme identifiant, le codec relit l'ancien format). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<fr.piko.filter.PikoFilter>> PIPE_FILTER =
            COMPONENTS.registerComponentType("pipe_filter", builder -> builder.persistent(fr.piko.filter.PikoFilter.CODEC)
                    .networkSynchronized(fr.piko.filter.PikoFilter.STREAM_CODEC));

    /** Recette gravee dans un motif de fabrication. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<fr.piko.storage.CraftingPattern>> CRAFTING_PATTERN =
            COMPONENTS.registerComponentType("crafting_pattern", builder -> builder.persistent(fr.piko.storage.CraftingPattern.CODEC)
                    .networkSynchronized(fr.piko.storage.CraftingPattern.STREAM_CODEC));

    /** Operation de machine gravee dans un motif de traitement. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<fr.piko.storage.ProcessingPattern>> PROCESSING_PATTERN =
            COMPONENTS.registerComponentType("processing_pattern", builder -> builder.persistent(fr.piko.storage.ProcessingPattern.CODEC)
                    .networkSynchronized(fr.piko.storage.ProcessingPattern.STREAM_CODEC));

    /** Memoire d'une tache de fabrication qu'un processeur casse n'a pas pu rendre au reseau : l'objet la garde, comme une boite de Shulker. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<fr.piko.storage.craft.CraftingMemory.Contents>> CRAFTING_MEMORY =
            COMPONENTS.registerComponentType("crafting_memory", builder -> builder.persistent(fr.piko.storage.craft.CraftingMemory.Contents.CODEC)
                    .networkSynchronized(fr.piko.storage.craft.CraftingMemory.Contents.STREAM_CODEC));

    /**
     * La grille 3 x 3 rangee dans un terminal de fabrication sans fil. Un composant a soi, comme {@code CRAFTING_INV} d'AE2, et pas le
     * {@code minecraft:container} vanilla, que d'autres mods lisent comme un contenant. Absent quand la grille est vide.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.world.item.component.ItemContainerContents>> CRAFTING_GRID =
            COMPONENTS.registerComponentType("crafting_grid", builder -> builder.persistent(net.minecraft.world.item.component.ItemContainerContents.CODEC)
                    .networkSynchronized(net.minecraft.world.item.component.ItemContainerContents.STREAM_CODEC));

    private PikoDataComponents() {}
}
