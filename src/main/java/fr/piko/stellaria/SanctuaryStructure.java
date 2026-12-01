package fr.piko.stellaria;

import com.mojang.serialization.MapCodec;
import fr.piko.stellaria.SanctuaryLayout.Cell;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** Sanctuaire stellaire : une forteresse de 3 x 3 salles qui flotte haut dans le ciel de Stellaria (Y 150 a 190). */
public class SanctuaryStructure extends Structure {
    public static final MapCodec<SanctuaryStructure> CODEC = simpleCodec(SanctuaryStructure::new);
    public static final int MIN_Y = 150;
    public static final int RANGE_Y = 40;

    public SanctuaryStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        var random = context.random();
        BlockPos origin = new BlockPos(chunk.getMinBlockX(), MIN_Y + random.nextInt(RANGE_Y), chunk.getMinBlockZ());
        List<Cell> cells = SanctuaryLayout.generate(random);
        Cell vault = cells.stream().filter(c -> c.room() == SanctuaryLayout.Room.VAULT).findFirst().orElseThrow();
        return Optional.of(new GenerationStub(origin, builder -> cells.forEach(cell ->
                builder.addPiece(new SanctuaryRoom(cell, origin, vault.gx(), vault.gz())))));
    }

    @Override
    public StructureType<?> type() {
        return StellariaStructures.SANCTUARY_TYPE.get();
    }
}
