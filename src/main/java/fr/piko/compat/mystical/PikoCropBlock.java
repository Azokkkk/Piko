package fr.piko.compat.mystical;

import com.blakebr0.mysticalagriculture.api.crop.Crop;
import com.blakebr0.mysticalagriculture.block.MysticalCropBlock;

/**
 * La plante d'une graine de Piko : celle de Mystical Agriculture, avec son propre nom ({@code block.mysticalagriculture.piko_orichalcum_crop},
 * « Plant d'orichalque ») au lieu de « Plant de %s ».
 */
public class PikoCropBlock extends MysticalCropBlock {
    private final String descriptionId;

    public PikoCropBlock(Crop crop) {
        super(crop);
        this.descriptionId = "block.mysticalagriculture." + crop.getNameWithSuffix("crop");
    }

    @Override
    public String getDescriptionId() {
        return descriptionId;
    }
}
