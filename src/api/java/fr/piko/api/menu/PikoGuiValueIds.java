package fr.piko.api.menu;

import fr.piko.api.PikoApi;
import fr.piko.api.PikoRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Les valeurs d'ecran de Piko qu'un ecran d'addon lit aussi : l'energie et la progression. Ce sont les memes entrees que celles des machines
 * de Piko ({@code piko:energy}...), liees au premier usage. Le bloc-entite d'addon les rend par {@link GuiValueSource#guiValue}.
 */
public final class PikoGuiValueIds {
    public static final DeferredHolder<GuiValueType, GuiValueType> ENERGY = of("energy");
    public static final DeferredHolder<GuiValueType, GuiValueType> MAX_ENERGY = of("max_energy");
    public static final DeferredHolder<GuiValueType, GuiValueType> PROGRESS = of("progress");
    public static final DeferredHolder<GuiValueType, GuiValueType> MAX_PROGRESS = of("max_progress");

    private PikoGuiValueIds() {}

    private static DeferredHolder<GuiValueType, GuiValueType> of(String name) {
        return DeferredHolder.create(PikoRegistries.GUI_VALUE_KEY, PikoApi.id(name));
    }
}
