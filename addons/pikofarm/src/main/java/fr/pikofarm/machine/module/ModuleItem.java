package fr.pikofarm.machine.module;

import fr.pikofarm.logic.RedstoneMode;
import fr.pikofarm.registry.FarmComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Un module : une cartouche qui se range dans une baie a modules, collee a une machine. Le module redstone porte son mode : un clic
 * droit en l'air le fait tourner (marche, arret, impulsion).
 */
public class ModuleItem extends Item {
    private final ModuleKind kind;

    public ModuleItem(ModuleKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public ModuleKind kind() {
        return kind;
    }

    /** Le mode d'un module redstone ; marche avec un signal s'il n'en a pas. */
    public static RedstoneMode redstoneMode(ItemStack stack) {
        return stack.getOrDefault(FarmComponents.REDSTONE_MODE.get(), RedstoneMode.RUN);
    }

    /** Passe au mode suivant et le rend. */
    public static RedstoneMode cycleRedstoneMode(ItemStack stack) {
        RedstoneMode next = redstoneMode(stack).next();
        stack.set(FarmComponents.REDSTONE_MODE.get(), next);
        return next;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (kind != ModuleKind.REDSTONE) {
            return super.use(level, player, hand);
        }
        if (!level.isClientSide) {
            RedstoneMode mode = cycleRedstoneMode(stack);
            player.displayClientMessage(Component.translatable("item.pikofarm.module.redstone.set",
                    Component.translatable("item.pikofarm.module.redstone." + mode.getSerializedName())), true);
            level.playSound(null, player.blockPosition(), SoundEvents.COMPARATOR_CLICK, SoundSource.PLAYERS, 0.5f, 1.0f);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.pikofarm.module." + kind.getSerializedName() + ".effect").withStyle(ChatFormatting.GRAY));
        if (kind == ModuleKind.REDSTONE) {
            tooltip.add(Component.translatable("item.pikofarm.module.redstone.mode",
                    Component.translatable("item.pikofarm.module.redstone." + redstoneMode(stack).getSerializedName()))
                    .withStyle(ChatFormatting.RED));
            tooltip.add(Component.translatable("item.pikofarm.module.redstone.cycle").withStyle(ChatFormatting.DARK_GRAY));
        }
        tooltip.add(Component.translatable("item.pikofarm.module.hint", kind.cap()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
