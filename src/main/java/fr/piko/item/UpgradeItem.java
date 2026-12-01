package fr.piko.item;

import fr.piko.api.machine.UpgradeCard;
import fr.piko.api.machine.UpgradeType;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Carte d'amelioration de machine (vitesse, efficacite, ejection ou capacite), de type range dans piko:upgrade_type. */
public class UpgradeItem extends Item implements UpgradeCard {
    private final ResourceKey<UpgradeType> type;

    public UpgradeItem(DeferredHolder<UpgradeType, UpgradeType> type, Properties properties) {
        super(properties);
        this.type = type.getKey();
    }

    @Override
    public ResourceKey<UpgradeType> upgradeType() {
        return type;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String key = "item." + type.location().getNamespace() + "." + type.location().getPath() + "_upgrade.desc";
        tooltip.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
        // la carte de vitesse va aussi dans l'importeur et l'exportateur (suggestion n° 13)
        if (type.equals(fr.piko.machine.PikoUpgradeTypes.SPEED.getKey())) {
            tooltip.add(Component.translatable("item.piko.speed_upgrade.transfer").withStyle(ChatFormatting.GRAY));
        }
    }
}
