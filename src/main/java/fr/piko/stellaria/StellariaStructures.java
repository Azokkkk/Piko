package fr.piko.stellaria;

import fr.piko.Piko;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Structures de Stellaria (le sanctuaire, l'Abime, la Couronne celeste, le Cadran et le Puits) : types enregistres ici, structures et placements en datagen. */
public final class StellariaStructures {
    public static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, Piko.MOD_ID);
    public static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, Piko.MOD_ID);

    public static final DeferredHolder<StructureType<?>, StructureType<SanctuaryStructure>> SANCTUARY_TYPE = TYPES.register("sanctuary",
            () -> () -> SanctuaryStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> SANCTUARY_ROOM = PIECES.register("sanctuary_room",
            () -> SanctuaryRoom::new);
    public static final DeferredHolder<StructureType<?>, StructureType<AbyssStructure>> ABYSS_TYPE = TYPES.register("abyss",
            () -> () -> AbyssStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> ABYSS_PIECE = PIECES.register("abyss",
            () -> AbyssPiece::new);
    public static final DeferredHolder<StructureType<?>, StructureType<CrownStructure>> CELESTIAL_CROWN_TYPE = TYPES.register("celestial_crown",
            () -> () -> CrownStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> CROWN_PIECE = PIECES.register("celestial_crown",
            () -> CrownPiece::new);
    public static final DeferredHolder<StructureType<?>, StructureType<DialStructure>> STAR_DIAL_TYPE = TYPES.register("star_dial",
            () -> () -> DialStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> DIAL_PIECE = PIECES.register("star_dial",
            () -> DialPiece::new);

    public static final DeferredHolder<StructureType<?>, StructureType<WellStructure>> GRAVITY_WELL_TYPE = TYPES.register("gravity_well",
            () -> () -> WellStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> WELL_PIECE = PIECES.register("gravity_well",
            () -> WellPiece::new);

    public static final ResourceKey<Structure> SANCTUARY = ResourceKey.create(Registries.STRUCTURE, Piko.id("sanctuary"));
    public static final ResourceKey<StructureSet> SANCTUARY_SET = ResourceKey.create(Registries.STRUCTURE_SET, Piko.id("sanctuary"));
    public static final ResourceKey<Structure> ABYSS = ResourceKey.create(Registries.STRUCTURE, Piko.id("abyss"));
    public static final ResourceKey<StructureSet> ABYSS_SET = ResourceKey.create(Registries.STRUCTURE_SET, Piko.id("abyss"));
    public static final ResourceKey<Structure> CELESTIAL_CROWN = ResourceKey.create(Registries.STRUCTURE, Piko.id("celestial_crown"));
    public static final ResourceKey<StructureSet> CELESTIAL_CROWN_SET = ResourceKey.create(Registries.STRUCTURE_SET, Piko.id("celestial_crown"));
    public static final ResourceKey<Structure> STAR_DIAL = ResourceKey.create(Registries.STRUCTURE, Piko.id("star_dial"));
    public static final ResourceKey<StructureSet> STAR_DIAL_SET = ResourceKey.create(Registries.STRUCTURE_SET, Piko.id("star_dial"));
    public static final ResourceKey<Structure> GRAVITY_WELL = ResourceKey.create(Registries.STRUCTURE, Piko.id("gravity_well"));
    public static final ResourceKey<StructureSet> GRAVITY_WELL_SET = ResourceKey.create(Registries.STRUCTURE_SET, Piko.id("gravity_well"));

    private StellariaStructures() {}
}
