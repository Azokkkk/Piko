package fr.piko.pikocat;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * Fiche d'un PikoCat dans le registre. En WORLD, la derniere position connue ; sur l'epaule ou en poche, le chat entier
 * en NBT ({@code stored}). Le metier et ses donnees y sont aussi, pour les metiers d'automatisation a venir.
 */
public record PikoCatRecord(UUID catId, String name, PikoCatState state, ResourceKey<Level> dimension, BlockPos pos, boolean sitting,
        @Nullable CompoundTag stored, ResourceLocation job, CompoundTag jobData) {
    public static final int FORMAT = 1;
    private static final ResourceKey<Level> OVERWORLD = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("format", FORMAT);
        tag.putUUID("catId", catId);
        tag.putString("name", name);
        tag.putString("state", state.name());
        tag.putString("dimension", dimension.location().toString());
        tag.putLong("pos", pos.asLong());
        tag.putBoolean("sitting", sitting);
        if (stored != null) {
            tag.put("stored", stored);
        }
        tag.putString("job", job.toString());
        tag.put("jobData", jobData);
        return tag;
    }

    /** Relit une fiche ; un etat inconnu donne WORLD, un metier absent ou illisible le compagnon. */
    public static PikoCatRecord load(CompoundTag tag) {
        UUID catId = tag.hasUUID("catId") ? tag.getUUID("catId") : new UUID(0, 0);
        PikoCatState state;
        try {
            state = PikoCatState.valueOf(tag.getString("state"));
        } catch (IllegalArgumentException e) {
            state = PikoCatState.WORLD;
        }
        ResourceLocation dimension = ResourceLocation.tryParse(tag.getString("dimension"));
        ResourceLocation job = ResourceLocation.tryParse(tag.getString("job"));
        return new PikoCatRecord(catId, tag.getString("name"), state,
                dimension == null || tag.getString("dimension").isEmpty() ? OVERWORLD : ResourceKey.create(Registries.DIMENSION, dimension),
                BlockPos.of(tag.getLong("pos")), tag.getBoolean("sitting"),
                tag.contains("stored", Tag.TAG_COMPOUND) ? tag.getCompound("stored") : null,
                job == null || tag.getString("job").isEmpty() ? PikoCatJobs.COMPANION : job, tag.getCompound("jobData"));
    }

    /** Le chat est dans le monde, a cette position ; plus de NBT garde. */
    public PikoCatRecord inWorld(ResourceKey<Level> dimension, BlockPos pos, boolean sitting) {
        return new PikoCatRecord(catId, name, PikoCatState.WORLD, dimension, pos, sitting, null, job, jobData);
    }

    /** Le chat quitte le monde (epaule ou poche) : on garde tout son NBT. */
    public PikoCatRecord stored(PikoCatState state, CompoundTag nbt) {
        return new PikoCatRecord(catId, name, state, dimension, pos, sitting, nbt, job, jobData);
    }
}
