package fr.piko.pikocat;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.pikocat.PikoCatUpgrade;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Les ameliorations d'addon posees sur un PikoCat, connues ou non : un niveau par identifiant. Elles se sauvegardent dans le meme tag
 * {@code upgrades} que celles de Piko, sous leur identifiant entier ({@code "monaddon:cape": 1}) ; une amelioration dont l'addon est
 * absent est gardee telle quelle et ne fait rien.
 */
public record AddonUpgrades(Map<ResourceLocation, Integer> levels) {
    public static final AddonUpgrades EMPTY = new AddonUpgrades(Map.of());
    /** Les cles de Piko dans le tag : ses cinq champs. */
    private static final Set<String> PIKO_KEYS = Set.of("claws", "collar", "bell", "goggles", "pads");

    public AddonUpgrades {
        levels = Collections.unmodifiableMap(new LinkedHashMap<>(levels));
    }

    /** Les ameliorations d'addon du tag : toute cle de la forme {@code espace:chemin} avec un niveau positif, hors de Piko. */
    public static AddonUpgrades load(CompoundTag upgrades) {
        Map<ResourceLocation, Integer> levels = new LinkedHashMap<>();
        for (String key : upgrades.getAllKeys()) {
            ResourceLocation id = PIKO_KEYS.contains(key) || key.indexOf(':') < 0 ? null : ResourceLocation.tryParse(key);
            int level = upgrades.getInt(key);
            if (id != null && !id.getNamespace().equals(Piko.MOD_ID) && level > 0) {
                levels.put(id, level);
            }
        }
        return levels.isEmpty() ? EMPTY : new AddonUpgrades(levels);
    }

    /** Ecrit ces ameliorations dans le tag de celles de Piko. */
    public void save(CompoundTag upgrades) {
        levels.forEach((id, level) -> upgrades.putInt(id.toString(), level));
    }

    public boolean isEmpty() {
        return levels.isEmpty();
    }

    public int level(ResourceLocation id) {
        return levels.getOrDefault(id, 0);
    }

    /** Le niveau qui compte pour cette amelioration du registre : celui pose, au plus son maximum actuel (un addon a pu en retirer). */
    public int level(net.minecraft.core.Holder<PikoCatUpgrade> upgrade) {
        return Math.min(level(upgrade.unwrapKey().orElseThrow().location()), upgrade.value().maxLevel());
    }

    /** Une copie avec ce niveau pour cette amelioration (0 la retire). */
    public AddonUpgrades with(ResourceLocation id, int level) {
        Map<ResourceLocation, Integer> copy = new LinkedHashMap<>(levels);
        if (level > 0) {
            copy.put(id, level);
        } else {
            copy.remove(id);
        }
        return copy.isEmpty() ? EMPTY : new AddonUpgrades(copy);
    }

    /** Celles dont l'addon est absent du registre. */
    public List<ResourceLocation> unknown() {
        return levels.keySet().stream().filter(id -> !PikoRegistries.PIKOCAT_UPGRADES.containsKey(id)).toList();
    }

    /** Seulement celles dont l'addon est absent : ce qui reste apres que la cle a molette a rendu les autres. */
    public AddonUpgrades onlyUnknown() {
        AddonUpgrades kept = EMPTY;
        for (ResourceLocation id : unknown()) {
            kept = kept.with(id, level(id));
        }
        return kept;
    }

    /** Les objets des ameliorations connues, a rendre au joueur. */
    public List<ItemStack> asItems() {
        List<ItemStack> items = new ArrayList<>();
        levels.forEach((id, level) -> {
            PikoCatUpgrade upgrade = PikoRegistries.PIKOCAT_UPGRADES.get(id);
            if (upgrade != null) {
                ItemStack stack = upgrade.stackOf(Math.min(level, upgrade.maxLevel()));
                if (!stack.isEmpty()) {
                    items.add(stack);
                }
            }
        });
        return items;
    }
}
