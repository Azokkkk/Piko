package fr.piko.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import fr.piko.registry.PikoDataComponents;
import fr.piko.storage.craft.CraftKey;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;

/**
 * Motif de fabrication commun : ce qu'une operation consomme, ce qu'elle produit et l'energie qu'elle coute.
 * Elle reste dans le meme paquet que ses implementations : c'est la condition d'une interface scellee hors module nomme.
 */
public sealed interface Pattern permits CraftingPattern, ProcessingPattern {
    // champ "kind" qui distribue vers le codec du motif ; un genre inconnu est une erreur, pas une exception
    Codec<Pattern> CODEC = Codec.STRING.partialDispatch("kind",
            pattern -> DataResult.success(pattern.kind()),
            kind -> switch (kind) {
                case "crafting" -> DataResult.<MapCodec<? extends Pattern>>success(CraftingPattern.MAP_CODEC);
                case "processing" -> DataResult.<MapCodec<? extends Pattern>>success(ProcessingPattern.MAP_CODEC);
                default -> DataResult.error(() -> "Genre de motif inconnu : " + kind);
            });

    /**
     * Motif porte par un objet : celui du composant de fabrication, sinon celui du composant de traitement, sinon celui d'un objet motif
     * d'addon ({@link fr.piko.api.autocraft.PatternItem}), lu comme un motif de traitement ({@link AddonPatterns}).
     */
    static Optional<Pattern> of(ItemStack stack) {
        CraftingPattern crafting = stack.get(PikoDataComponents.CRAFTING_PATTERN.get());
        if (crafting != null) {
            return Optional.of(crafting);
        }
        ProcessingPattern processing = stack.get(PikoDataComponents.PROCESSING_PATTERN.get());
        if (processing != null) {
            return Optional.of(processing);
        }
        return AddonPatterns.of(stack).map(pattern -> pattern);
    }

    /** Genre du motif, tel qu'il est ecrit dans le champ "kind" : "crafting" ou "processing". */
    String kind();

    /** Ressources consommees par une operation, dans un ordre stable. */
    Map<CraftKey, Long> inputs();

    /** Ressources produites par une operation, dans un ordre stable. La premiere est la sortie principale. */
    Map<CraftKey, Long> outputs();

    /** Sortie principale : la premiere de {@link #outputs()}. */
    default CraftKey primaryOutput() {
        return outputs().keySet().iterator().next();
    }

    /** Quantite produite de la sortie principale par une operation. */
    default long primaryCount() {
        return outputs().values().iterator().next();
    }

    /** Energie (FE) consommee par une operation. */
    int energyPerOperation();
}
