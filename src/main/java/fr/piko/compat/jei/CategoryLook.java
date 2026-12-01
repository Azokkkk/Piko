package fr.piko.compat.jei;

import fr.piko.api.machine.RecipePage;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * Le titre, l'icone et la duree par defaut de la page JEI d'un genre de recette de machine (sans rien de JEI : se teste sans lui).
 *
 * @param ticks la duree d'une recette qui n'en donne pas
 */
record CategoryLook(Component title, ItemLike icon, int ticks) {
    /** La duree d'une recette d'un genre que rien ne decrit : celle du four de vanilla. */
    static final int DEFAULT_TICKS = 200;

    /**
     * Une machine de traitement qui travaille le genre donne son nom, son bloc et sa duree, comme avant. Sinon le titre est le texte
     * {@code recipe_kind.<espace>.<nom>} du genre, avec l'icone et la duree de sa {@link RecipePage}, ou la barriere et 200 ticks sans elle.
     */
    static CategoryLook of(ResourceLocation kindId, Optional<RecipePage> page, @Nullable ItemLike machine, int machineTicks) {
        if (machine != null) {
            return new CategoryLook(new ItemStack(machine).getHoverName(), machine, machineTicks);
        }
        Component title = Component.translatable("recipe_kind." + kindId.getNamespace() + "." + kindId.getPath());
        return page.map(p -> new CategoryLook(title, p.icon().get(), p.defaultTicks()))
                .orElseGet(() -> new CategoryLook(title, Items.BARRIER, DEFAULT_TICKS));
    }
}
