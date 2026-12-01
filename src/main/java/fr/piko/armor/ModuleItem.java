package fr.piko.armor;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Module a installer sur l'armure Nova. type null = module vierge (ingredient). */
public class ModuleItem extends Item {
    @Nullable
    private final ModuleType type;

    public ModuleItem(@Nullable ModuleType type, Properties properties) {
        super(properties);
        this.type = type;
    }

    @Nullable
    public ModuleType type() {
        return type;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (type == null) {
            tooltip.add(Component.translatable("tooltip.piko.blank_module").withStyle(ChatFormatting.GRAY));
            return;
        }
        describe(type.key(), fr.piko.api.PikoRegistries.NOVA_MODULES.get(type.key()), tooltip);
    }

    /** Description, piece et niveau maximal d'un module : pour ceux de Piko ici, pour ceux des addons par PikoTooltips. */
    public static void describe(net.minecraft.resources.ResourceLocation id, fr.piko.api.nova.NovaModule module, List<Component> tooltip) {
        tooltip.add(Component.translatable(fr.piko.api.nova.NovaModule.translationKey(id) + ".desc").withStyle(ChatFormatting.GRAY));
        Component slot = module.slot() == null
                ? Component.translatable("tooltip.piko.any_piece")
                : Component.translatable("tooltip.piko.piece." + module.slot().getName());
        tooltip.add(Component.translatable("tooltip.piko.installs_on", slot).withStyle(ChatFormatting.DARK_AQUA));
        if (module.maxLevel() > 1) {
            tooltip.add(Component.translatable("tooltip.piko.max_level", module.maxLevel()).withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
