package fr.piko.armor;

import fr.piko.registry.PikoSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;

/** Module scanner du casque : repere les minerais autour du joueur (particules + resume). */
public final class OreScanner {
    public static final int RADIUS = 12;
    public static final int COST = 10_000;
    private static final int MAX_MARKERS = 96;

    private OreScanner() {}

    public static void scan(ServerPlayer player) {
        ItemStack helmet = NovaArmorEffects.nova(player, EquipmentSlot.HEAD);
        if (helmet.isEmpty() || !NovaArmorItem.modules(helmet).enabled(ModuleType.ORE_SCANNER)) {
            player.displayClientMessage(Component.translatable("message.piko.scanner_missing").withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!NovaEnergy.tryDrain(helmet, COST)) {
            player.displayClientMessage(Component.translatable("message.piko.not_enough_energy").withStyle(ChatFormatting.RED), true);
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos center = player.blockPosition();
        List<BlockPos> ores = new ArrayList<>();
        Map<Block, Integer> counts = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-RADIUS, -RADIUS, -RADIUS), center.offset(RADIUS, RADIUS, RADIUS))) {
            var state = level.getBlockState(pos);
            if (state.is(Tags.Blocks.ORES)) {
                ores.add(pos.immutable());
                counts.merge(state.getBlock(), 1, Integer::sum);
            }
        }
        ores.sort(Comparator.comparingDouble(pos -> pos.distSqr(center)));
        for (BlockPos pos : ores.subList(0, Math.min(MAX_MARKERS, ores.size()))) {
            level.sendParticles(player, ParticleTypes.END_ROD, true, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    4, 0.25, 0.25, 0.25, 0.0);
        }
        level.playSound(null, center, PikoSounds.ORE_SCAN.get(), SoundSource.PLAYERS, 1.0f, 1.0f);

        if (ores.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.piko.scan_none"), true);
            return;
        }
        MutableComponent summary = Component.translatable("message.piko.scan_result", ores.size()).withStyle(ChatFormatting.AQUA);
        counts.entrySet().stream().sorted(Map.Entry.<Block, Integer>comparingByValue().reversed()).limit(4).forEach(entry ->
                summary.append(Component.literal("  " + entry.getValue() + "× ").withStyle(ChatFormatting.WHITE))
                        .append(entry.getKey().getName().withStyle(ChatFormatting.GRAY)));
        player.displayClientMessage(summary, true);
    }
}
