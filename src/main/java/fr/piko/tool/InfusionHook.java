package fr.piko.tool;

import fr.piko.api.infusion.InfusionType;
import fr.piko.api.infusion.PikoInfusions;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Ce que Piko installe dans {@link PikoInfusions} : le composant des impregnations, et la cible lue par {@link InfusionFit}. */
public final class InfusionHook implements PikoInfusions.Hook {
    @Override
    public List<ResourceLocation> on(ItemStack stack) {
        return PikoToolItem.infusions(stack).ids();
    }

    @Override
    public boolean fits(InfusionType type, ItemStack stack) {
        return InfusionFit.fits(type.target(), stack);
    }
}
