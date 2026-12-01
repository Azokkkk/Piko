package fr.piko.api.menu;

import net.minecraft.core.Holder;

/** Ce qui fournit, cote serveur, les valeurs d'ecran d'une machine : 0 pour une valeur que l'ecran n'affiche pas. */
@FunctionalInterface
public interface GuiValueSource {
    int guiValue(Holder<GuiValueType> value);
}
