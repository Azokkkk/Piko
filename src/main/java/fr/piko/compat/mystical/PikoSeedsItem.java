package fr.piko.compat.mystical;

import com.blakebr0.mysticalagriculture.api.crop.Crop;
import com.blakebr0.mysticalagriculture.item.MysticalSeedsItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** La graine d'une ressource de Piko, avec son propre nom ({@code item.mysticalagriculture.piko_orichalcum_seeds}, « Graines d'orichalque »). */
public class PikoSeedsItem extends MysticalSeedsItem {
    private final String descriptionId;

    public PikoSeedsItem(Crop crop) {
        super(crop);
        this.descriptionId = "item.mysticalagriculture." + crop.getNameWithSuffix("seeds");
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
