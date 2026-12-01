package fr.piko.api.infusion;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * L'effet d'une impregnation ou d'une combinaison d'addon : des rappels que Piko appelle aux memes endroits que ses propres effets,
 * pour chaque impregnation connue d'un outil ou d'une piece d'armure stellaire, puis pour chaque combinaison active. Toutes les
 * methodes ne font rien par defaut : on ne reecrit que celles dont on a besoin.
 */
public interface InfusionEffect {
    /** Aucun effet en plus (celles de Piko : leurs effets sont dans son code). */
    InfusionEffect NONE = new InfusionEffect() {};

    /** Un bloc casse par l'outil va lacher ses objets ; on peut les changer. Seulement pour les outils. */
    default void onDrops(BlockDropsEvent event, ItemStack tool) {}

    /** Vitesse de minage avec l'outil en main principale ; on la change par {@code event.setNewSpeed}. */
    default void breakSpeed(PlayerEvent.BreakSpeed event, ItemStack tool) {}

    /** Les attributs de l'objet sont lus ; on ajoute des modificateurs par {@code event.addModifier}. */
    default void attributes(ItemAttributeModifierEvent event) {}

    /** Chaque tick, l'objet est dans l'inventaire d'une entite (porte ou non), des deux cotes. */
    default void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {}
}
