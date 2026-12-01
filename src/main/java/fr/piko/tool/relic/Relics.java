package fr.piko.tool.relic;

import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolKind;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Les reliques d'une epee. Une epee en abyssium en porte une au plus, dans le composant piko:relic. Une epee sans composant n'en a pas ;
 * un identifiant inconnu (autre version du mod) est garde tel quel et ne compte pour aucune relique.
 */
public final class Relics {
    private Relics() {}

    /** Une epee Piko en abyssium (palier connu) peut porter une relique. */
    public static boolean accepts(ItemStack sword) {
        return sword.getItem() instanceof PikoToolItem tool && tool.kind() == ToolKind.SWORD && ToolStats.knownTier(sword) == ToolTier.ABYSSIUM;
    }

    /** La relique connue de l'epee ; vide sans composant ou avec un identifiant inconnu. */
    public static Optional<Relic> of(ItemStack sword) {
        ResourceLocation key = rawKey(sword);
        return key == null ? Optional.empty() : Relic.byKey(key);
    }

    /** L'identifiant range, connu ou non. */
    @Nullable
    public static ResourceLocation rawKey(ItemStack sword) {
        return sword.get(PikoDataComponents.RELIC.get());
    }

    /** Pose la relique et rend l'objet de l'ancienne relique connue ; null s'il n'y en avait pas ou si elle est inconnue (pas d'objet a rendre). */
    @Nullable
    public static ItemStack set(ItemStack sword, Relic relic) {
        Optional<Relic> previous = of(sword);
        sword.set(PikoDataComponents.RELIC.get(), relic.key());
        return previous.map(old -> new ItemStack(item(old))).orElse(null);
    }

    public static Item item(Relic relic) {
        return switch (relic) {
            case NOVA -> PikoItems.NOVA_RELIC.get();
            case AFTERSTRIKE -> PikoItems.AFTERSTRIKE_RELIC.get();
            case HORIZON -> PikoItems.HORIZON_RELIC.get();
        };
    }
}
