package fr.piko.compat.mystical;

import com.blakebr0.mysticalagriculture.api.crop.Crop;
import com.blakebr0.mysticalagriculture.item.MysticalEssenceItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** L'essence d'une graine de Piko, avec son propre nom ({@code item.mysticalagriculture.piko_orichalcum_essence}, « Essence d'orichalque »). */
public class PikoEssenceItem extends MysticalEssenceItem {
    private final String descriptionId;

    public PikoEssenceItem(Crop crop) {
        super(crop);
        this.descriptionId = "item.mysticalagriculture." + crop.getNameWithSuffix("essence");
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(descriptionId);
    }

    @Override
    public Component getDescription() {
        return Component.translatable(descriptionId);
    }

    @Override
    public String getDescriptionId() {
        return descriptionId;
    }
}
