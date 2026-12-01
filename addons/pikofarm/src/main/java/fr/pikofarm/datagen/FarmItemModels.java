package fr.pikofarm.datagen;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.machine.module.ModuleItem;
import fr.pikofarm.registry.FarmItems;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.BlockItem;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** Les objets simples de PikoFarm : une image plate (textures/item) ; les modules, leur cartouche en 3D. */
public final class FarmItemModels extends ItemModelProvider {
    public FarmItemModels(PackOutput output, ExistingFileHelper files) {
        super(output, PikoFarm.MOD_ID, files);
    }

    @Override
    protected void registerModels() {
        FarmItems.ITEMS.getEntries().forEach(item -> {
            if (item.get() instanceof ModuleItem module) {
                // un module : sa cartouche en 3D, celle que montre la baie
                withExistingParent(item.getId().getPath(), PikoFarm.id("block/m3d/module_item_" + module.kind().getSerializedName()));
            } else if (!(item.get() instanceof BlockItem)) {
                basicItem(item.get());
            }
        });
    }
}
