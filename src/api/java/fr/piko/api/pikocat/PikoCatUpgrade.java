package fr.piko.api.pikocat;

import fr.piko.api.PikoRegistries;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * Un emplacement d'amelioration du PikoCat ({@code piko:pikocat_upgrade}). Le joueur la pose d'un clic droit sur son chat, objet en
 * main : {@code items.get(n - 1)} donne le niveau {@code n}. Un autre niveau du meme emplacement remplace le precedent, dont l'objet
 * revient au joueur ; la cle a molette les rend tous.
 */
public record PikoCatUpgrade(List<? extends Supplier<? extends ItemLike>> items, PikoCatUpgradeEffect effect) {
    public PikoCatUpgrade {
        items = List.copyOf(items);
        Objects.requireNonNull(effect, "effect");
        if (items.isEmpty()) {
            throw new IllegalArgumentException("au moins un objet (le niveau 1)");
        }
    }

    /** Le niveau le plus haut : le nombre d'objets. */
    public int maxLevel() {
        return items.size();
    }

    /** Le niveau que donne cet objet, 0 s'il n'est pas un des siens. */
    public int levelOf(ItemStack stack) {
        for (int i = 0; i < items.size(); i++) {
            if (stack.is(items.get(i).get().asItem())) {
                return i + 1;
            }
        }
        return 0;
    }

    /** L'objet de ce niveau, vide pour 0 ou au-dela du maximum. */
    public ItemStack stackOf(int level) {
        return level < 1 || level > items.size() ? ItemStack.EMPTY : new ItemStack(items.get(level - 1).get());
    }

    /** L'amelioration et le niveau de cet objet : la premiere du registre (par identifiant numerique). */
    public static Optional<Found> forItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        return PikoRegistries.PIKOCAT_UPGRADES.holders().map(holder -> new Found(holder, holder.value().levelOf(stack)))
                .filter(found -> found.level() > 0).findFirst();
    }

    /** Une amelioration du registre et le niveau que donne l'objet tenu. */
    public record Found(Holder<PikoCatUpgrade> upgrade, int level) {}
}
