package fr.piko.api.nova;

import fr.piko.api.PikoRegistries;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * Un module de l'armure Nova ({@code piko:nova_module}). Il s'installe a la station de modification sur la piece {@code slot} (toute
 * piece si null), jusqu'au niveau {@code maxLevel}, avec l'objet {@code item}, qui sert aussi d'icone. Il coute {@code energyPerTick}
 * FE par tick (multiplie par le niveau si {@code costPerLevel}) quand {@link NovaModuleEffect#drawing} le dit. {@code color} est celle
 * de son lisere dans les ecrans et le HUD (ARGB). Son nom est la cle {@link #translationKey(ResourceLocation)}, sa description la meme
 * suivie de {@code .desc}.
 */
public record NovaModule(@Nullable EquipmentSlot slot, int maxLevel, int energyPerTick, boolean costPerLevel, int color,
                         Supplier<? extends ItemLike> item, NovaModuleEffect effect) {
    public NovaModule {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(effect, "effect");
        if (maxLevel < 1 || energyPerTick < 0) {
            throw new IllegalArgumentException("niveau maximal au moins 1, cout positif ou nul : " + maxLevel + ", " + energyPerTick);
        }
    }

    /** Le module va-t-il sur cette piece ? */
    public boolean fits(@Nullable EquipmentSlot armorSlot) {
        return slot == null || slot == armorSlot;
    }

    /** Cout d'un tick a ce niveau, la condition comprise. */
    public int costPerTick(Player player, int level) {
        return effect.drawing(player) ? displayCost(level) : 0;
    }

    /** Cout d'un tick a ce niveau quand le module tire, pour les ecrans. */
    public int displayCost(int level) {
        return energyPerTick * (costPerLevel ? level : 1);
    }

    /** Le module de cet objet : le premier du registre (par identifiant numerique). */
    public static Optional<Holder<NovaModule>> forItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        return PikoRegistries.NOVA_MODULES.holders().filter(holder -> stack.is(holder.value().item().get().asItem()))
                .<Holder<NovaModule>>map(h -> h).findFirst();
    }

    /** La cle de texte du nom : {@code module.<espace>.<chemin>}. */
    public static String translationKey(ResourceLocation id) {
        return "module." + id.getNamespace() + "." + id.getPath();
    }
}
