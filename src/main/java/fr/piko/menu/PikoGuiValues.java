package fr.piko.menu;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.menu.GuiValueType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Les jetons des valeurs d'ecran de Piko, un par constante de {@link GuiValue}, dans le registre de l'API piko:gui_value. */
public final class PikoGuiValues {
    public static final DeferredRegister<GuiValueType> TYPES = DeferredRegister.create(PikoRegistries.GUI_VALUE_KEY, Piko.MOD_ID);

    private PikoGuiValues() {}

    public static void register(IEventBus modBus) {
        GuiValue.values(); // force l'enregistrement de chaque jeton
        TYPES.register(modBus);
    }
}
