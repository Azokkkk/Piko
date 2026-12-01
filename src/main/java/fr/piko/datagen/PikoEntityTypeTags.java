package fr.piko.datagen;

import fr.piko.Piko;
import fr.piko.registry.PikoEntities;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.EntityTypeTagsProvider;
import net.minecraft.tags.EntityTypeTags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** Tags des entites de Piko. */
public class PikoEntityTypeTags extends EntityTypeTagsProvider {
    public PikoEntityTypeTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup, ExistingFileHelper files) {
        super(output, lookup, Piko.MOD_ID, files);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        // l'orbe de priere de l'Archonte se renvoie d'un coup, comme une boule de feu de Ghast (renvoi vanilla des projectiles)
        tag(EntityTypeTags.REDIRECTABLE_PROJECTILE).add(PikoEntities.PRAYER_ORB.get());
    }
}
