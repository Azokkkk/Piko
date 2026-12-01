package fr.piko.api.infusion;

import fr.piko.api.PikoRegistries;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Une impregnation de l'autel de Piko ({@code piko:infusion}). Elle s'applique avec un liquide ({@code amount} mB, verse dans l'autel)
 * ou avec un catalyseur (un objet dans la case de catalyseur, {@code amount} vaut 0), jamais les deux. Elle occupe une case de l'objet,
 * ne va que sur ce que vise {@code target}, donne les niveaux d'enchantement de {@code enchantments} (le plus haut gagne, enchantement
 * ou autre impregnation) et peut avoir un effet ({@link InfusionEffect}).
 *
 * <p>Son nom est la cle {@link #translationKey(ResourceLocation)} ; {@code color} colore la ligne de l'infobulle (ARGB).
 */
public record InfusionType(int color, InfusionTarget target, @Nullable Supplier<? extends Fluid> fluid, int amount,
                           @Nullable Supplier<? extends ItemLike> catalyst, Map<ResourceKey<Enchantment>, Integer> enchantments,
                           InfusionEffect effect) {
    public InfusionType {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(effect, "effect");
        if ((fluid == null) == (catalyst == null)) {
            throw new IllegalArgumentException("une impregnation a un liquide ou un catalyseur, pas les deux ni aucun");
        }
        if (fluid != null ? amount <= 0 : amount != 0) {
            throw new IllegalArgumentException("quantite de liquide strictement positive, ou 0 avec un catalyseur : " + amount);
        }
        enchantments.forEach((key, level) -> {
            if (level == null || level < 1) {
                throw new IllegalArgumentException("niveau d'enchantement au moins 1 : " + key.location() + " " + level);
            }
        });
        enchantments = Map.copyOf(enchantments);
    }

    /** Une impregnation au liquide, sans enchantement ni effet. */
    public static InfusionType withFluid(int color, InfusionTarget target, Supplier<? extends Fluid> fluid, int amount) {
        return new InfusionType(color, target, Objects.requireNonNull(fluid, "fluid"), amount, null, Map.of(), InfusionEffect.NONE);
    }

    /** Une impregnation a catalyseur, sans enchantement ni effet. */
    public static InfusionType withCatalyst(int color, InfusionTarget target, Supplier<? extends ItemLike> catalyst) {
        return new InfusionType(color, target, null, 0, Objects.requireNonNull(catalyst, "catalyst"), Map.of(), InfusionEffect.NONE);
    }

    /** Une copie qui donne aussi cet enchantement a ce niveau. */
    public InfusionType enchant(ResourceKey<Enchantment> enchantment, int level) {
        Map<ResourceKey<Enchantment>, Integer> more = new HashMap<>(enchantments);
        more.put(enchantment, level);
        return new InfusionType(color, target, fluid, amount, catalyst, more, effect);
    }

    /** Une copie avec cet effet. */
    public InfusionType effect(InfusionEffect newEffect) {
        return new InfusionType(color, target, fluid, amount, catalyst, enchantments, newEffect);
    }

    /** Le liquide est-il celui de l'impregnation ? */
    public boolean matches(FluidStack stack) {
        return fluid != null && !stack.isEmpty() && stack.getFluid().isSame(fluid.get());
    }

    /** L'objet est-il son catalyseur ? */
    public boolean matches(ItemStack stack) {
        return catalyst != null && !stack.isEmpty() && stack.is(catalyst.get().asItem());
    }

    /** L'impregnation va-t-elle sur cet objet (sa cible, et un outil ou une piece d'armure stellaire de Piko) ? */
    public boolean fits(ItemStack stack) {
        return PikoInfusions.fits(this, stack);
    }

    /** L'impregnation versee avec ce liquide : la premiere du registre (par identifiant numerique). */
    public static Optional<Holder<InfusionType>> forFluid(FluidStack stack) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        return PikoRegistries.INFUSIONS.holders().filter(holder -> holder.value().matches(stack)).<Holder<InfusionType>>map(h -> h).findFirst();
    }

    /** L'impregnation dont cet objet est le catalyseur : la premiere du registre (par identifiant numerique). */
    public static Optional<Holder<InfusionType>> forCatalyst(ItemStack stack) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        return PikoRegistries.INFUSIONS.holders().filter(holder -> holder.value().matches(stack)).<Holder<InfusionType>>map(h -> h).findFirst();
    }

    /** La cle de texte du nom : {@code infusion.<espace>.<chemin>}. */
    public static String translationKey(ResourceLocation id) {
        return "infusion." + id.getNamespace() + "." + id.getPath();
    }
}
