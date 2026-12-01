package fr.piko.storage;

import fr.piko.PikoConfig;
import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.energy.EnergyHelper;
import fr.piko.registry.PikoTags;
import fr.piko.api.text.Grouping;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Chargeur sans fil ({@link WirelessChargerBlockEntity}). Le poser en fait son proprietaire, lie d'office. Accroupi + clic droit, main vide :
 * se lier ou se delier. Clic droit : son etat. Clic droit a la cle par le proprietaire : retire les autres joueurs (sinon la cle le tourne).
 */
public class WirelessChargerBlock extends NetworkMachineBlock {
    public WirelessChargerBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties, type);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player && level.getBlockEntity(pos) instanceof WirelessChargerBlockEntity charger) {
            charger.setOwner(player);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.is(PikoTags.Items.WRENCHES) && !player.isSecondaryUseActive()
                && level.getBlockEntity(pos) instanceof WirelessChargerBlockEntity charger && charger.isOwner(player)
                && charger.linked().size() > 1) {
            if (!level.isClientSide) {
                int removed = charger.removeOthers();
                player.displayClientMessage(Component.translatable("message.piko.wireless_charger.removed", removed), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WirelessChargerBlockEntity charger)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            if (player.isSecondaryUseActive()) {
                boolean now = charger.toggleLink(player);
                player.displayClientMessage(Component.translatable(now ? "message.piko.wireless_charger.linked" : "message.piko.wireless_charger.unlinked")
                        .withStyle(now ? ChatFormatting.AQUA : ChatFormatting.GRAY), true);
            } else {
                status(charger, level, pos).forEach(line -> player.displayClientMessage(line, false));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** L'etat du chargeur dans la discussion : proprietaire, joueurs lies, reseau, dernier passage. */
    public static List<Component> status(WirelessChargerBlockEntity charger, Level level, BlockPos pos) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("message.piko.wireless_charger.owner",
                charger.ownerName().isEmpty() ? "?" : charger.ownerName()).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("message.piko.wireless_charger.players", charger.linked().size(),
                String.join(", ", charger.linkedNames())));
        if (charger.stopped()) {
            lines.add(Component.translatable("message.piko.wireless_charger.stopped").withStyle(ChatFormatting.RED));
        } else if (!StorageNetworkManager.isOnline(level, pos)) {
            lines.add(Component.translatable("message.piko.wireless_charger.offline").withStyle(ChatFormatting.RED));
        } else {
            lines.add(Component.translatable("message.piko.wireless_charger.network",
                    EnergyHelper.format(NetworkEnergy.available(level, pos)), Grouping.grouped(PikoConfig.WIRELESS_CHARGER_FE_PER_TICK.get()),
                    PikoConfig.WIRELESS_CHARGER_LOSS_PERCENT.get()));
            lines.add(Component.translatable("message.piko.wireless_charger.given", EnergyHelper.format(charger.lastGiven())));
        }
        return lines;
    }
}
