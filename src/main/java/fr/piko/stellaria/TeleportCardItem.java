package fr.piko.stellaria;

import fr.piko.energy.EnergyHelper;
import fr.piko.registry.PikoDataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Carte de teleportation : clic sur un premier teleporteur (il est enregistre), puis sur un second : les deux sont
 * relies dans les deux sens. Accroupi : enregistre a nouveau. La carte de navigation stellaire relie aussi deux
 * dimensions differentes.
 */
public class TeleportCardItem extends Item {
    private final boolean navigation;

    public TeleportCardItem(boolean navigation, Properties properties) {
        super(properties);
        this.navigation = navigation;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof TeleporterBlockEntity teleporter)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        GlobalPos here = GlobalPos.of(level.dimension(), pos);
        GlobalPos stored = stack.get(PikoDataComponents.TELEPORT_LINK.get());
        if (stored == null || (player != null && player.isSecondaryUseActive())) {
            stack.set(PikoDataComponents.TELEPORT_LINK.get(), here);
            tell(player, Component.translatable("message.piko.card.saved", pos.getX(), pos.getY(), pos.getZ()));
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.5f);
            return InteractionResult.CONSUME;
        }
        if (stored.equals(here)) {
            tell(player, Component.translatable("message.piko.card.same"));
            return InteractionResult.FAIL;
        }
        if (stored.dimension() != here.dimension() && !navigation) {
            tell(player, Component.translatable("message.piko.card.needs_navigation"));
            return InteractionResult.FAIL;
        }
        ServerLevel otherLevel = level.getServer().getLevel(stored.dimension());
        if (otherLevel == null || !(otherLevel.getBlockEntity(stored.pos()) instanceof TeleporterBlockEntity other)) {
            stack.remove(PikoDataComponents.TELEPORT_LINK.get());
            tell(player, Component.translatable("message.piko.card.lost"));
            return InteractionResult.FAIL;
        }
        teleporter.link(stored);
        other.link(here);
        stack.remove(PikoDataComponents.TELEPORT_LINK.get());
        tell(player, Component.translatable("message.piko.card.linked", EnergyHelper.format(teleporter.cost())));
        level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 1.4f);
        return InteractionResult.CONSUME;
    }

    private static void tell(Player player, Component message) {
        if (player != null) {
            player.displayClientMessage(message, true);
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(PikoDataComponents.TELEPORT_LINK.get()) || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        GlobalPos stored = stack.get(PikoDataComponents.TELEPORT_LINK.get());
        if (stored != null) {
            tooltip.add(Component.translatable("item.piko.teleport_card.saved", stored.pos().getX(), stored.pos().getY(), stored.pos().getZ(),
                    stored.dimension().location().getPath()).withStyle(ChatFormatting.AQUA));
        }
        tooltip.add(Component.translatable(navigation ? "item.piko.navigation_card.desc" : "item.piko.teleport_card.desc")
                .withStyle(ChatFormatting.GRAY));
    }
}
