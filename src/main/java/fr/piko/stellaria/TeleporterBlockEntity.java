package fr.piko.stellaria;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.energy.EnergyHelper;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.registry.PikoBlockEntities;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Teleporteur : reste debout dessus {@link #WARMUP} ticks et tu arrives sur le teleporteur relie. Il emmene aussi
 * les animaux et les creatures (pratique pour un troupeau). Cout : {@link #BASE_COST} + {@link #COST_PER_BLOCK} par bloc,
 * ou {@link #CROSS_DIMENSION_COST} vers une autre dimension. A l'arrivee, il faut descendre avant de pouvoir repartir.
 */
public class TeleporterBlockEntity extends PoweredBlockEntity implements MachineGuiHost {
    public static final int CAPACITY = 4_000_000;
    public static final int MAX_RECEIVE = 64_000;
    public static final int BASE_COST = 20_000;
    public static final int COST_PER_BLOCK = 100;
    public static final int CROSS_DIMENSION_COST = 500_000;
    public static final int WARMUP = 30;
    public static final int STATUS_UNLINKED = 10, STATUS_LINKED = 11, STATUS_OTHER_DIMENSION = 12, STATUS_NO_ENERGY = 13;
    private static final IItemHandlerModifiable NO_ITEMS = new ItemStackHandler(0);

    @Nullable
    private GlobalPos link;
    @Nullable
    private UUID standing;
    private int standingTicks;
    /** Joueurs arrives ici qui ne sont pas encore descendus. */
    private final Set<UUID> arrived = new HashSet<>();

    public TeleporterBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.TELEPORTER.get(), pos, state, CAPACITY, MAX_RECEIVE, 0);
    }

    @Nullable
    public GlobalPos link() {
        return link;
    }

    public void link(@Nullable GlobalPos target) {
        link = target;
        setChanged();
    }

    /** Energie demandee par un voyage, 0 sans lien. */
    public int cost() {
        if (link == null || level == null) {
            return 0;
        }
        if (link.dimension() != level.dimension()) {
            return CROSS_DIMENSION_COST;
        }
        double distance = Math.sqrt(link.pos().distSqr(worldPosition));
        return (int) Math.min(Integer.MAX_VALUE, BASE_COST + COST_PER_BLOCK * Math.round(distance));
    }

    @Override
    public void serverTick() {
        List<LivingEntity> on = level.getEntitiesOfClass(LivingEntity.class,
                new AABB(worldPosition.getX() + 0.05, worldPosition.getY() + 1, worldPosition.getZ() + 0.05,
                        worldPosition.getX() + 0.95, worldPosition.getY() + 1.6, worldPosition.getZ() + 0.95),
                entity -> entity.isAlive() && !entity.isSpectator() && entity.canUsePortal(false));
        arrived.removeIf(id -> on.stream().noneMatch(entity -> entity.getUUID().equals(id)));
        LivingEntity candidate = on.stream().filter(entity -> !arrived.contains(entity.getUUID())).findFirst().orElse(null);
        if (candidate == null) {
            standing = null;
            standingTicks = 0;
        } else if (!candidate.getUUID().equals(standing)) {
            standing = candidate.getUUID();
            standingTicks = 0;
        } else if (++standingTicks >= WARMUP) {
            teleport(candidate);
            standing = null;
            standingTicks = 0;
        } else if (level instanceof ServerLevel server && standingTicks % 3 == 0) {
            server.sendParticles(ParticleTypes.PORTAL, candidate.getX(), candidate.getY() + 1, candidate.getZ(), 6, 0.3, 0.6, 0.3, 0.4);
        }
        boolean ready = link != null && energy.getEnergyStored() >= cost();
        BlockState state = getBlockState();
        if (state.getValue(MachineBlock.LIT) != ready) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, ready), Block.UPDATE_CLIENTS);
        }
    }

    private void teleport(LivingEntity entity) {
        arrived.add(entity.getUUID());
        if (link == null) {
            tell(entity, Component.translatable("message.piko.teleporter.unlinked"));
            return;
        }
        ServerLevel target = ((ServerLevel) level).getServer().getLevel(link.dimension());
        if (target == null || !(target.getBlockEntity(link.pos()) instanceof TeleporterBlockEntity other)) {
            tell(entity, Component.translatable("message.piko.teleporter.lost"));
            link(null);
            return;
        }
        int cost = cost();
        if (energy.getEnergyStored() < cost) {
            tell(entity, Component.translatable("message.piko.teleporter.no_energy", EnergyHelper.format(cost)));
            return;
        }
        energy.forceExtract(cost);
        other.arrived.add(entity.getUUID());
        ServerLevel here = (ServerLevel) level;
        here.sendParticles(ParticleTypes.REVERSE_PORTAL, entity.getX(), entity.getY() + 1, entity.getZ(), 40, 0.3, 0.8, 0.3, 0.1);
        here.playSound(null, worldPosition, fr.piko.registry.PikoSounds.TELEPORT.get(), SoundSource.BLOCKS, 1f, 1f);
        BlockPos pad = link.pos();
        double x = pad.getX() + 0.5, y = pad.getY() + 1, z = pad.getZ() + 0.5;
        if (entity instanceof ServerPlayer player) {
            player.teleportTo(target, x, y, z, player.getYRot(), player.getXRot());
            StellariaAdvancements.award(player, "teleporter");
        } else if (target == here) {
            entity.teleportTo(x, y, z);
        } else {
            entity.changeDimension(new DimensionTransition(target, new Vec3(x, y, z), Vec3.ZERO, entity.getYRot(), entity.getXRot(),
                    DimensionTransition.DO_NOTHING));
        }
        entity.resetFallDistance();
        target.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y + 1, z, 40, 0.3, 0.8, 0.3, 0.1);
        target.playSound(null, pad, fr.piko.registry.PikoSounds.TELEPORT.get(), SoundSource.BLOCKS, 1f, 1.15f);
        setChanged();
    }

    private static void tell(LivingEntity entity, Component message) {
        if (entity instanceof ServerPlayer player) {
            player.displayClientMessage(message, true);
        }
    }

    @Override
    public IItemHandlerModifiable guiItems() {
        return NO_ITEMS;
    }

    @Override
    public MachineLayout guiLayout() {
        return MachineLayout.energyOnly();
    }

    @Override
    public int guiValue(GuiValue value) {
        return switch (value) {
            case ENERGY -> energy.getEnergyStored();
            case MAX_ENERGY -> energy.getMaxEnergyStored();
            case STATUS -> link == null ? STATUS_UNLINKED : energy.getEnergyStored() < cost() ? STATUS_NO_ENERGY
                    : link.dimension() != level.dimension() ? STATUS_OTHER_DIMENSION : STATUS_LINKED;
            case DETAIL -> cost();
            case LINK_X -> link == null ? 0 : link.pos().getX();
            case LINK_Y -> link == null ? 0 : link.pos().getY();
            case LINK_Z -> link == null ? 0 : link.pos().getZ();
            default -> 0;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (link != null) {
            GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, link).ifSuccess(encoded -> tag.put("link", encoded));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        link = tag.contains("link") ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get("link")).result().orElse(null) : null;
    }
}
