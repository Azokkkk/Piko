package fr.piko.pikocat;

import fr.piko.network.PikoCatShoulderPayload;
import fr.piko.stellaria.StellariaAdvancements;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.neoforge.common.Tags;

/**
 * Le PikoCat sur l'epaule de son maitre : hors du monde (son NBT est dans la fiche), il y dort, y donne ses effets (lunettes,
 * clochette, coussinets) et descend sur un double accroupissement.
 */
public final class PikoCatShoulder {
    public static final int BELL_INTERVAL = 200, GOGGLES_INTERVAL = 100, NIGHT_VISION_TICKS = 400, BELL_RADIUS = 8;
    private static final int SLEEP_STEP = 20;

    private PikoCatShoulder() {}

    /** Il monte sur l'epaule : il quitte le monde, sa fiche passe en SHOULDER, et ceux qui voient le maitre en sont prevenus. */
    public static boolean mount(PikoCat cat, ServerPlayer owner) {
        if (!owner.getUUID().equals(cat.getOwnerUUID())) {
            return false;
        }
        // Sur l'epaule, il suit : il redescendra debout
        cat.setOrderedToSit(false);
        cat.setInSittingPose(false);
        if (!PikoCatService.store(cat, PikoCatState.SHOULDER)) {
            return false;
        }
        owner.serverLevel().playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.CAT_PURR, SoundSource.NEUTRAL, 1f, 1.25f);
        PikoCatShoulderPayload.send(owner);
        StellariaAdvancements.award(owner, "pikocat_shoulder");
        return true;
    }

    /** Il descend aux pieds du maitre ; faux (et le maitre est prevenu) s'il n'y a pas la place, il reste alors sur l'epaule. */
    public static boolean dismount(ServerPlayer owner) {
        if (stored(owner) == null) {
            return false;
        }
        if (PikoCatService.release(owner) == null) {
            owner.displayClientMessage(Component.translatable("message.piko.pikocat.no_room"), true);
            return false;
        }
        PikoCatShoulderPayload.send(owner);
        return true;
    }

    /** Le NBT du chat sur l'epaule de ce maitre, ou null s'il n'y est pas. */
    @Nullable
    public static CompoundTag stored(ServerPlayer owner) {
        return PikoCatRegistry.get(owner.server).get(owner.getUUID()).filter(record -> record.state() == PikoCatState.SHOULDER)
                .map(PikoCatRecord::stored).orElse(null);
    }

    /** Endormi (K.O. pas encore fini) dans son NBT. */
    public static boolean sleeping(CompoundTag nbt) {
        return nbt.getInt("KnockoutTicks") > 0;
    }

    /**
     * Chaque tick du maitre ; toutes les secondes, les ameliorations d'addon recoivent leur niveau, le sommeil s'ecoule (reveil a mi-PV), et eveille il donne ses effets : vision
     * nocturne toutes les 5 s avec les lunettes, minerai le plus proche toutes les 10 s avec la clochette.
     */
    public static void tick(ServerPlayer owner, long gameTime) {
        if (gameTime % SLEEP_STEP != 0) {
            return;
        }
        CompoundTag nbt = stored(owner);
        shoulderAddons(owner, nbt == null || sleeping(nbt) ? AddonUpgrades.EMPTY : AddonUpgrades.load(nbt.getCompound("upgrades")));
        if (nbt == null) {
            return;
        }
        if (sleeping(nbt)) {
            int left = Math.max(0, nbt.getInt("KnockoutTicks") - SLEEP_STEP);
            nbt.putInt("KnockoutTicks", left);
            if (left == 0) {
                PikoCatUpgrades upgrades = PikoCatUpgrades.load(nbt.getCompound("upgrades"));
                float max = PikoCat.BASE_HEALTH + (upgrades.collar() ? PikoCat.COLLAR_HEALTH : 0);
                nbt.putFloat("Health", Math.max(nbt.getFloat("Health"), max / 2));
                PikoCatShoulderPayload.send(owner);
            }
            PikoCatRegistry.get(owner.server).setDirty();
            return;
        }
        PikoCatUpgrades upgrades = PikoCatUpgrades.load(nbt.getCompound("upgrades"));
        if (upgrades.goggles() && gameTime % GOGGLES_INTERVAL == 0) {
            owner.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, NIGHT_VISION_TICKS, 0, true, false, true));
        }
        if (upgrades.bell() && gameTime % BELL_INTERVAL == 0) {
            ServerLevel level = owner.serverLevel();
            BlockPos ore = nearestOre(level, owner.blockPosition(), BELL_RADIUS);
            if (ore != null) {
                // Visible du maitre seul, comme le scanner de minerai
                level.sendParticles(owner, ParticleTypes.END_ROD, true, ore.getX() + 0.5, ore.getY() + 0.5, ore.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.0);
                owner.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 0.5f, 2.0f);
            }
        }
    }

    /** Chaque amelioration d'addon du registre recoit son niveau sur le chat de l'epaule (0 sans chat eveille ou sans elle). */
    private static void shoulderAddons(ServerPlayer owner, AddonUpgrades upgrades) {
        fr.piko.api.PikoRegistries.PIKOCAT_UPGRADES.holders().forEach(holder -> {
            var id = holder.key().location();
            if (!id.getNamespace().equals(fr.piko.Piko.MOD_ID)) {
                var effect = holder.value().effect();
                fr.piko.addon.AddonCalls.run(effect, "shoulderTick", () -> effect.shoulderTick(owner, upgrades.level(holder)));
            }
        });
    }

    /** Le minerai ({@code c:ores}) le plus proche dans un cube de cote 2 x radius + 1, ou null. */
    @Nullable
    public static BlockPos nearestOre(ServerLevel level, BlockPos center, int radius) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            double distance = pos.distSqr(center);
            if (distance < bestDistance && level.getBlockState(pos).is(Tags.Blocks.ORES)) {
                best = pos.immutable();
                bestDistance = distance;
            }
        }
        return best;
    }

    /** Les coussinets d'un chat eveille sur l'epaule divisent les degats de chute par deux. */
    public static float fallMultiplier(ServerPlayer owner) {
        CompoundTag nbt = stored(owner);
        return nbt != null && !sleeping(nbt) && PikoCatUpgrades.load(nbt.getCompound("upgrades")).pads() ? 0.5f : 1f;
    }
}
