package fr.piko.stellaria;

import fr.piko.Piko;
import fr.piko.api.stellaria.AstrolabeTarget;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Les cibles de Piko pour l'astrolabe, rangees dans le registre {@code piko:astrolabe_target} (dans cet ordre, avant celles des addons).
 * Leur nom est {@code astrolabe.piko.target.*}.
 */
public enum PikoAstrolabeTarget {
    SANCTUARY("sanctuary", StellariaStructures.SANCTUARY, 24),
    ABYSS("abyss", StellariaStructures.ABYSS, 18),
    /** Toujours en fin d'enum : l'ordre du registre est l'ordre du cycle, et ne change pas pour les astrolabes deja gardes. */
    CROWN("celestial_crown", StellariaStructures.CELESTIAL_CROWN, 12),
    /** Le Cadran, arene du Chronarque : apres la Couronne, toujours en fin d'enum. */
    DIAL("star_dial", StellariaStructures.STAR_DIAL, 12),
    /** Le Puits, arene du Devoreur d'etoiles : apres le Cadran, toujours en fin d'enum. */
    WELL("gravity_well", StellariaStructures.GRAVITY_WELL, 9);

    private final String name;
    private final ResourceKey<Structure> structure;
    private final int searchRadius;

    /** {@code searchRadius} : rayon de recherche en cases de placement, pour la meme portee en blocs partout (24 x 48 = 18 x 64 troncons, environ 18 400 blocs). */
    PikoAstrolabeTarget(String name, ResourceKey<Structure> structure, int searchRadius) {
        this.name = name;
        this.structure = structure;
        this.searchRadius = searchRadius;
    }

    public ResourceLocation key() {
        return Piko.id(name);
    }

    public ResourceKey<Structure> structure() {
        return structure;
    }

    public int searchRadius() {
        return searchRadius;
    }

    /** L'entree du registre : dans Stellaria ; l'Abime montre son autel (qui peut s'ecarter de 48 blocs du milieu de sa case), la Couronne et le Cadran leur socle, le Puits son autel. */
    public AstrolabeTarget toTarget() {
        return switch (this) {
            case SANCTUARY -> new AstrolabeTarget(structure, searchRadius, Stellaria.LEVEL);
            case ABYSS -> new AstrolabeTarget(structure, searchRadius, Stellaria.LEVEL, (level, located) -> AbyssStructure.altarIn(
                    new ChunkPos(located), level.getChunkSource().getGenerator(), level, level.getChunkSource().randomState()).orElse(located));
            case CROWN -> new AstrolabeTarget(structure, searchRadius, Stellaria.LEVEL, (level, located) -> CrownStructure.centerIn(
                    new ChunkPos(located), level.getChunkSource().getGenerator(), level, level.getChunkSource().randomState())
                    .map(CrownLayout::socle).orElse(located));
            case DIAL -> new AstrolabeTarget(structure, searchRadius, Stellaria.LEVEL, (level, located) -> DialStructure.centerIn(
                    new ChunkPos(located), level.getChunkSource().getGenerator(), level, level.getChunkSource().randomState())
                    .map(DialLayout::socle).orElse(located));
            case WELL -> new AstrolabeTarget(structure, searchRadius, Stellaria.LEVEL, (level, located) -> WellStructure.centerIn(
                    new ChunkPos(located), level.getChunkSource().getGenerator(), level, level.getChunkSource().randomState())
                    .map(WellLayout::altar).orElse(located));
        };
    }
}
