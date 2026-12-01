package fr.pikofarm.resource;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.logic.AnalysisMath;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Ce que fait une ferme du serveur : un objet que donne une recette d'essences de Mystical Agriculture ({@code tier}, le palier
 * de la culture, de 1 a 5 et plus) ou Productive Bees ({@link #BEES}), et le nombre d'objets que la recette donne par essence. Le
 * catalogue en fait une matiere copiable (design, tableau des valeurs).
 *
 * @param item  l'objet produit
 * @param count le nombre d'objets par cycle de synthese (borne par le catalogue)
 * @param tier  le palier de la culture de Mystical, ou {@link #BEES} pour un objet que seules les abeilles donnent
 */
public record FarmOutput(Item item, int count, int tier) {
    /** Le palier d'un objet que seules les abeilles donnent. */
    public static final int BEES = 0;
    /** Le catalyseur du rang III. */
    public static final ResourceLocation NETHER_CATALYST = PikoFarm.id("nether_catalyst");

    /** La definition d'une matiere de ferme : l'objet s'analyse lui-meme et se produit {@code count} fois par cycle. */
    public ResourceDefinition definition(int count) {
        int rank;
        int stability;
        int matter;
        if (tier <= BEES) {
            rank = 2;
            stability = 75;
            matter = 4;
        } else if (tier == 1) {
            rank = 1;
            stability = 95;
            matter = 1;
        } else if (tier == 2) {
            rank = 1;
            stability = 90;
            matter = 2;
        } else if (tier == 3) {
            rank = 2;
            stability = 80;
            matter = 4;
        } else if (tier == 4) {
            rank = 2;
            stability = 70;
            matter = 4;
        } else {
            rank = 3;
            stability = 50;
            matter = 8;
        }
        ResourceLocation catalyst = rank >= 3 ? NETHER_CATALYST : ResourceDefinition.CARBON;
        Ingredient self = Ingredient.of(item);
        // un objet qui s'empile moins que l'analyse n'en demande (un disque) s'analyse par piles pleines : sinon jamais
        Optional<Integer> analysis = item.getDefaultMaxStackSize() < AnalysisMath.count(rank)
                ? Optional.of(item.getDefaultMaxStackSize()) : Optional.empty();
        return new ResourceDefinition(List.of(self), self, rank, stability, matter, catalyst, false, Optional.empty(), analysis,
                Optional.empty(), Optional.empty(), count);
    }

    /** Le palier qui l'emporte entre deux : une culture de Mystical avant les abeilles seules, puis le plus bas. */
    static boolean before(FarmOutput a, FarmOutput b) {
        if ((a.tier > BEES) != (b.tier > BEES)) {
            return a.tier > BEES;
        }
        if (a.tier != b.tier) {
            return a.tier < b.tier;
        }
        return a.count > b.count;
    }
}
