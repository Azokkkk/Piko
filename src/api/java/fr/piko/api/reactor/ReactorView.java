package fr.piko.api.reactor;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Le Reacteur Stellaire vu par un addon, cote serveur : ce que {@link ReactorTickEvent} et {@link ReactorButtonEvent} donnent a lire. */
public interface ReactorView {
    /** Le niveau du controleur. */
    Level level();

    /** La position du controleur. */
    BlockPos pos();

    /** Le reacteur est forme. */
    boolean isFormed();

    /** Cote du cube (3 a 9), ou 0 s'il n'est pas forme. */
    int side();

    /**
     * Une cellule brule en ce moment : forme, cellule en cours, pas en pause, et quelqu'un pour prendre (de la place dans la reserve, de
     * la vapeur donnee). Reserve pleine et rien a donner, le reacteur est en veille : faux, et la cellule ne s'use pas.
     */
    boolean isRunning();

    /** Le combustible qui brule, s'il est connu du registre ; null sinon. */
    @Nullable
    Holder<ReactorFuel> burningFuel();

    /** Une copie des cellules en attente dans la case du controleur. */
    ItemStack loadedFuel();

    /** Le nombre de pieces de coque d'addon de ce genre dans le reacteur forme. */
    int modifierCount(ResourceKey<ReactorModifier> modifier);

    /** Les positions de ces pieces, dans l'ordre de la mesure. */
    List<BlockPos> modifierPositions(ResourceKey<ReactorModifier> modifier);

    /** La production de Piko (FE/t) avant les ecouteurs : base x n² x energie du combustible ; 0 s'il n'est pas forme. */
    long baseProduction();
}
