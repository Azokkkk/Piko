package fr.piko.storage;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.registry.PikoItems;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Point d'acces sans fil ({@link WirelessAccessPointBlockEntity}). Clic droit avec un amplificateur de portee : il l'ajoute. Accroupi + clic
 * droit, main vide : il en rend un. Clic droit, main vide : son etat (portee, amplificateurs, consommation, en service ou non).
 */
public class WirelessAccessPointBlock extends NetworkMachineBlock {
    public WirelessAccessPointBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties, type);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(PikoItems.RANGE_AMPLIFIER.get()) || !(level.getBlockEntity(pos) instanceof WirelessAccessPointBlockEntity point)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!level.isClientSide) {
            if (point.addAmplifier()) {
                stack.consume(1, player);
                player.displayClientMessage(Component.translatable("message.piko.access_point.amplified", point.range(), point.amplifiers(),
                        WirelessAccessPointBlockEntity.MAX_AMPLIFIERS).withStyle(ChatFormatting.AQUA), true);
            } else {
                player.displayClientMessage(Component.translatable("message.piko.access_point.full", WirelessAccessPointBlockEntity.MAX_AMPLIFIERS)
                        .withStyle(ChatFormatting.RED), true);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WirelessAccessPointBlockEntity point)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            if (player.isSecondaryUseActive()) {
                if (point.removeAmplifier()) {
                    player.getInventory().placeItemBackInInventory(new ItemStack(PikoItems.RANGE_AMPLIFIER.get()));
                    player.displayClientMessage(Component.translatable("message.piko.access_point.amplified", point.range(), point.amplifiers(),
                            WirelessAccessPointBlockEntity.MAX_AMPLIFIERS), true);
                } else {
                    player.displayClientMessage(Component.translatable("message.piko.access_point.no_amplifier").withStyle(ChatFormatting.GRAY), true);
                }
            } else {
                status(point).forEach(line -> player.displayClientMessage(line, false));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Son etat dans la discussion : portee et amplificateurs, puis en service (et ce qu'il prend au reseau) ou hors service. */
    public static List<Component> status(WirelessAccessPointBlockEntity point) {
        return List.of(Component.translatable("message.piko.access_point.status", point.range(), point.amplifiers(),
                        WirelessAccessPointBlockEntity.MAX_AMPLIFIERS).withStyle(ChatFormatting.AQUA),
                point.isActive() ? Component.translatable("message.piko.access_point.active", point.energyPerTick())
                        : Component.translatable("message.piko.access_point.inactive", point.energyPerTick()).withStyle(ChatFormatting.RED));
    }

    /** L'objet du bloc : sa portee et sa consommation. */
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.piko.access_point", WirelessAccessPointBlockEntity.BASE_RANGE,
                WirelessAccessPointBlockEntity.ENERGY_PER_TICK).withStyle(ChatFormatting.GRAY));
    }

    /**
     * En service, des etincelles s'ecartent de la tete de l'antenne (wireless_access_point) ; sans le
     * bourdonnement des machines : un point d'acces reste allume en permanence.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(MachineBlock.LIT) || random.nextInt(3) != 0) {
            return;
        }
        Direction facing = state.getValue(MachineBlock.FACING);
        double angle = random.nextDouble() * Math.PI * 2;
        Vec3 tip = MachineBlock.modelPoint(pos, facing, 8, 25, 8);
        level.addParticle(ParticleTypes.ELECTRIC_SPARK, tip.x, tip.y, tip.z, Math.cos(angle) * 0.06, 0.01, Math.sin(angle) * 0.06);
    }
}
