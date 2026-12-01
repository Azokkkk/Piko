package fr.piko.pikocat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * Un metier de PikoCat : les goals qu'il pose sur le chat et ses donnees propres. Aujourd'hui seulement le compagnon ;
 * demain la recolte d'un champ ou d'autres automatisations, enregistrees dans {@link PikoCatJobs}.
 */
public interface PikoCatJob {
    ResourceLocation id();

    /** Pose les goals du metier (cote serveur). */
    void start(PikoCat cat);

    /** Retire tout ce que {@link #start} a pose. */
    void stop(PikoCat cat);

    CompoundTag save();

    void load(CompoundTag tag);
}
