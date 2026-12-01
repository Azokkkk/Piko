package fr.pikofarm;

import com.mojang.logging.LogUtils;
import fr.piko.api.PikoApi;
import fr.pikofarm.registry.FarmBlockEntities;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmComponents;
import fr.pikofarm.registry.FarmFamilies;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmMenus;
import fr.pikofarm.registry.FarmModules;
import fr.pikofarm.registry.FarmRecipes;
import fr.pikofarm.registry.FarmRoles;
import fr.pikofarm.registry.FarmCreativeTab;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.registry.FarmKinds;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** PikoFarm, l'addon de Piko : on analyse une matiere, on range son ADN, puis on la reproduit en machine. */
@Mod(PikoFarm.MOD_ID)
public final class PikoFarm {
    public static final String MOD_ID = "pikofarm";
    public static final Logger LOGGER = LogUtils.getLogger();
    /** La plus ancienne API de Piko qui a tout ce dont l'addon se sert. */
    public static final String MIN_API = "0.19.0";

    public PikoFarm(IEventBus modBus, ModContainer container) {
        if (!apiAtLeast(PikoApi.VERSION, MIN_API)) {
            throw new IllegalStateException("PikoFarm demande l'API de Piko " + MIN_API + " ou plus, trouve " + PikoApi.VERSION);
        }
        FarmComponents.COMPONENTS.register(modBus);
        FarmBlocks.BLOCKS.register(modBus);
        FarmItems.ITEMS.register(modBus);
        FarmBlockEntities.BLOCK_ENTITIES.register(modBus);
        FarmMenus.MENUS.register(modBus);
        FarmRecipes.KINDS.register(modBus);
        FarmRecipes.TYPES.register(modBus);
        FarmRecipes.SERIALIZERS.register(modBus);
        FarmFamilies.FAMILIES.register(modBus);
        FarmModules.MODULES.register(modBus);
        FarmGuiValues.GUI_VALUES.register(modBus);
        fr.pikofarm.registry.FarmAttachments.ATTACHMENTS.register(modBus);
        fr.pikofarm.reactor.FarmReactor.FUELS.register(modBus);
        fr.pikofarm.reactor.FarmReactor.MODIFIERS.register(modBus);
        FarmRoles.ROLES.register(modBus);
        FarmKinds.KINDS.register(modBus);
        FarmCreativeTab.TABS.register(modBus);
        fr.pikofarm.registry.FarmCodex.CHAPTERS.register(modBus);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    /** Vrai si la version {@code actual} (x.y.z) est au moins {@code minimum}. */
    public static boolean apiAtLeast(String actual, String minimum) {
        String[] a = actual.split("[.-]");
        String[] m = minimum.split("[.-]");
        for (int i = 0; i < 3; i++) {
            int x = i < a.length ? parse(a[i]) : 0;
            int y = i < m.length ? parse(m[i]) : 0;
            if (x != y) {
                return x > y;
            }
        }
        return true;
    }

    private static int parse(String part) {
        try {
            return Integer.parseInt(part);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
