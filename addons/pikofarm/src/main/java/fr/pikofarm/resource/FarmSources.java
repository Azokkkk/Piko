package fr.pikofarm.resource;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.compat.mystical.MysticalOutputs;
import fr.pikofarm.compat.productivebees.BeeOutputs;
import fr.pikofarm.compat.productivebees.CombBridge;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.fml.ModList;

/**
 * Ce que font les fermes du serveur, lu dans ses recettes : Mystical Agriculture et Productive Bees, chacun s'il est charge. Une
 * sortie des abeilles qui est une essence de palier de Mystical prend ce palier (une essence de supremium reste du rang III). Une ferme
 * illisible (une autre version de son API) ne donne rien, sans empecher l'autre.
 */
public final class FarmSources {
    /** Ce que font les fermes, et la sortie principale du rayon de chaque abeille. */
    public record Read(List<FarmOutput> outputs, Map<ResourceLocation, Item> combs) {
        public static final Read EMPTY = new Read(List.of(), Map.of());

        public Read {
            outputs = List.copyOf(outputs);
            combs = Map.copyOf(combs);
        }
    }

    private FarmSources() {}

    public static Read read(RecipeManager recipes, HolderLookup.Provider registries) {
        List<FarmOutput> outputs = new ArrayList<>();
        Map<Item, Integer> tierEssences = Map.of();
        if (loaded(MysticalOutputs.MOD_ID)) {
            try {
                outputs.addAll(MysticalOutputs.read(recipes, registries));
                tierEssences = MysticalOutputs.tierEssences();
            } catch (RuntimeException | LinkageError e) {
                PikoFarm.LOGGER.error("PikoFarm : cultures de Mystical Agriculture illisibles", e);
            }
        }
        Map<ResourceLocation, Item> combs = Map.of();
        if (loaded(CombBridge.MOD_ID)) {
            try {
                BeeOutputs.Read bees = BeeOutputs.read(recipes, registries);
                for (Item item : bees.items()) {
                    outputs.add(new FarmOutput(item, 1, tierEssences.getOrDefault(item, FarmOutput.BEES)));
                }
                combs = bees.combs();
            } catch (RuntimeException | LinkageError e) {
                PikoFarm.LOGGER.error("PikoFarm : recettes de Productive Bees illisibles", e);
            }
        }
        return new Read(outputs, combs);
    }

    private static boolean loaded(String mod) {
        return ModList.get() != null && ModList.get().isLoaded(mod);
    }
}
