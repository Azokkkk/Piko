package fr.piko.tool;

import fr.piko.api.infusion.InfusionType;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Les enchantements que donnent les impregnations connues d'un objet (donnee {@code enchantments} du registre {@code piko:infusion}) :
 * le plus haut niveau gagne, entre impregnations et enchantements de l'objet.
 */
public final class InfusionEnchantments {
    private InfusionEnchantments() {}

    public static int level(Infusions infusions, Holder<Enchantment> enchantment) {
        int best = 0;
        for (Holder<InfusionType> type : infusions.known()) {
            for (Map.Entry<ResourceKey<Enchantment>, Integer> entry : type.value().enchantments().entrySet()) {
                if (enchantment.is(entry.getKey())) {
                    best = Math.max(best, entry.getValue());
                }
            }
        }
        return best;
    }

    public static ItemEnchantments withInfusions(ItemEnchantments base, Infusions infusions, HolderLookup.RegistryLookup<Enchantment> lookup) {
        if (infusions.size() == 0) {
            return base;
        }
        ItemEnchantments.Mutable all = new ItemEnchantments.Mutable(base);
        for (Holder<InfusionType> type : infusions.known()) {
            type.value().enchantments().forEach((key, level) -> lookup.get(key).ifPresent(holder -> all.upgrade(holder, level)));
        }
        return all.toImmutable();
    }
}
