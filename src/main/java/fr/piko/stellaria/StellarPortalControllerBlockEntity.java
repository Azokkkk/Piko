package fr.piko.stellaria;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Controleur du portail stellaire. Il ouvre l'anneau quand le cadre est complet et que sa reserve atteint
 * {@link #OPEN_COST}, le garde ouvert ({@link #KEEP_COST} par tick) et paye chaque passage ({@link #CROSS_COST}).
 * Dans Stellaria tout est gratuit : on ne doit jamais pouvoir y rester coince.
 * <p>
 * Au premier passage vers Stellaria, une plateforme d'arrivee avec son propre portail est construite au-dessus
 * des memes coordonnees ; les deux controleurs restent relies.
 */
public class StellarPortalControllerBlockEntity extends PoweredBlockEntity implements MachineGuiHost {
    public static final int CAPACITY = 2_000_000;
    public static final int MAX_RECEIVE = 64_000;
    public static final int OPEN_COST = 1_000_000;
    public static final int KEEP_COST = 200;
    public static final int CROSS_COST = 25_000;
    public static final int STATUS_FRAME = 1, STATUS_ENERGY = 2, STATUS_OPEN = 3, STATUS_REDSTONE = 4, STATUS_FREE = 5, STATUS_BLOCKED = 6;
    /** Cle du point d'arrivee du joueur dans Stellaria (donnees persistantes), pour le rattraper s'il tombe. */
    public static final String ARRIVAL_TAG = "piko_stellaria_arrival";
    private static final IItemHandlerModifiable NO_ITEMS = new ItemStackHandler(0);

    @Nullable
    private Direction.Axis openAxis;
    @Nullable
    private GlobalPos link;
    private int status = STATUS_FRAME;
    private int missing = StellarPortalShape.FRAME_BLOCKS;
    private long lastWarning;

    public StellarPortalControllerBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.STELLAR_PORTAL_CONTROLLER.get(), pos, state, CAPACITY, MAX_RECEIVE, 0);
    }

    public boolean isOpen() {
        return openAxis != null;
    }

    @Nullable
    public GlobalPos link() {
        return link;
    }

    private boolean free() {
        return level != null && Stellaria.is(level);
    }

    @Override
    public void serverTick() {
        boolean check = (level.getGameTime() + worldPosition.asLong()) % 20 == 0;
        boolean redstone = check && level.hasNeighborSignal(worldPosition);
        if (openAxis != null) {
            if (!free()) {
                if (energy.getEnergyStored() < KEEP_COST) {
                    close();
                    status = STATUS_ENERGY;
                } else {
                    energy.forceExtract(KEEP_COST);
                }
            }
            if (openAxis != null && check && (redstone || StellarPortalShape.missing(level, worldPosition, openAxis) > 0)) {
                close();
                status = redstone ? STATUS_REDSTONE : STATUS_FRAME;
            }
        } else if (check) {
            tryOpen(redstone);
        }
        BlockState state = getBlockState();
        if (state.getValue(MachineBlock.LIT) != (openAxis != null)) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, openAxis != null), Block.UPDATE_CLIENTS);
        }
    }

    private void tryOpen(boolean redstone) {
        missing = StellarPortalShape.missing(level, worldPosition);
        Direction.Axis axis = StellarPortalShape.find(level, worldPosition);
        if (axis == null) {
            status = STATUS_FRAME;
        } else if (redstone) {
            status = STATUS_REDSTONE;
        } else if (!StellarPortalShape.interiorFree(level, worldPosition, axis)) {
            status = STATUS_BLOCKED;
        } else if (!free() && energy.getEnergyStored() < OPEN_COST) {
            status = STATUS_ENERGY;
        } else {
            if (!free()) {
                energy.forceExtract(OPEN_COST);
            }
            open(axis);
        }
    }

    /** Remplit l'ouverture de portail (sans mise a jour des voisins : les blocs se tiennent entre eux). */
    public void open(Direction.Axis axis) {
        BlockState portal = PikoBlocks.STELLAR_PORTAL.get().defaultBlockState().setValue(StellarPortalBlock.AXIS, axis);
        for (BlockPos pos : StellarPortalShape.interior(worldPosition, axis)) {
            level.setBlock(pos, portal, Block.UPDATE_CLIENTS);
        }
        openAxis = axis;
        status = free() ? STATUS_FREE : STATUS_OPEN;
        level.playSound(null, worldPosition.above(2), fr.piko.registry.PikoSounds.PORTAL_OPEN.get(), SoundSource.BLOCKS, 1.2f, 1f);
        if (level instanceof ServerLevel server) {
            BlockPos center = worldPosition.above(2);
            server.sendParticles(ParticleTypes.END_ROD, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 40, 0.8, 1.2, 0.8, 0.05);
        }
        setChanged();
    }

    public void close() {
        if (openAxis == null || level == null) {
            return;
        }
        for (BlockPos pos : StellarPortalShape.interior(worldPosition, openAxis)) {
            if (level.getBlockState(pos).is(PikoBlocks.STELLAR_PORTAL.get())) {
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        openAxis = null;
        level.playSound(null, worldPosition.above(2), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1f, 1.2f);
        setChanged();
    }

    /**
     * Destination d'une entite qui traverse : l'autre cote du lien, ou une nouvelle plateforme dans Stellaria,
     * ou la surface de l'Overworld si le portail a ete construit dans Stellaria sans lien. Null si impossible.
     */
    @Nullable
    public DimensionTransition travel(ServerLevel from, Entity entity) {
        MinecraftServer server = from.getServer();
        ServerLevel target = Stellaria.is(from) ? server.overworld() : server.getLevel(Stellaria.LEVEL);
        return target == null ? null : travel(from, target, entity);
    }

    /** A l'arrivee, le souffle du portail stellaire (a la place du son du portail du Nether). */
    private static final DimensionTransition.PostDimensionTransition PLAY_TRAVEL_SOUND = entity -> entity.level().playSound(null,
            entity.blockPosition(), fr.piko.registry.PikoSounds.PORTAL_TRAVEL.get(), net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1f);

    /** Meme chose vers un monde donne (le serveur de test de Minecraft n'a pas les dimensions des datapacks). */
    @Nullable
    public DimensionTransition travel(ServerLevel from, ServerLevel target, Entity entity) {
        boolean leaving = Stellaria.is(from);
        if (openAxis == null) {
            return null;
        }
        if (!leaving && energy.getEnergyStored() < CROSS_COST) {
            warn(entity, Component.translatable("message.piko.portal.no_energy", fr.piko.energy.EnergyHelper.format(CROSS_COST)));
            return null;
        }
        Direction facing = getBlockState().getValue(MachineBlock.FACING);
        StellarPortalControllerBlockEntity other = linkedController(target);
        if (other == null && !leaving) {
            other = arrivalIn(target, facing);
        }
        Vec3 arrival;
        float yaw;
        if (other != null) {
            Direction out = other.getBlockState().getValue(MachineBlock.FACING);
            arrival = Vec3.atBottomCenterOf(other.worldPosition.above().relative(out, 2));
            yaw = out.toYRot();
            link = GlobalPos.of(target.dimension(), other.worldPosition);
            other.link = GlobalPos.of(from.dimension(), worldPosition);
            other.setChanged();
        } else {
            // Portail construit dans Stellaria sans lien : on rentre a la surface de l'Overworld
            target.getChunk(worldPosition.getX() >> 4, worldPosition.getZ() >> 4);
            arrival = Vec3.atBottomCenterOf(target.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, worldPosition));
            yaw = entity.getYRot();
        }
        if (!leaving) {
            energy.forceExtract(CROSS_COST);
            if (entity instanceof ServerPlayer player) {
                player.getPersistentData().putLong(ARRIVAL_TAG, BlockPos.containing(arrival).asLong());
            }
        }
        setChanged();
        return new DimensionTransition(target, arrival, Vec3.ZERO, yaw, entity.getXRot(),
                PLAY_TRAVEL_SOUND.then(DimensionTransition.PLACE_PORTAL_TICKET));
    }

    @Nullable
    private StellarPortalControllerBlockEntity linkedController(ServerLevel target) {
        if (link == null || link.dimension() != target.dimension()) {
            return null;
        }
        return target.getBlockEntity(link.pos()) instanceof StellarPortalControllerBlockEntity other ? other : null;
    }

    /**
     * Un controleur deja construit pres des memes coordonnees dans Stellaria, sinon une nouvelle plateforme : posee sur
     * le dessus des iles (ciel ouvert au-dessus), jamais plus bas que {@link Stellaria#ARRIVAL_Y}.
     */
    private StellarPortalControllerBlockEntity arrivalIn(ServerLevel stellaria, Direction facing) {
        int x = worldPosition.getX(), z = worldPosition.getZ();
        int top = Stellaria.ARRIVAL_Y;
        for (int dx = -4; dx <= 4; dx += 4) {
            for (int dz = -4; dz <= 4; dz += 4) {
                var chunk = stellaria.getChunk((x + dx) >> 4, (z + dz) >> 4);
                for (var be : chunk.getBlockEntities().values()) {
                    if (be instanceof StellarPortalControllerBlockEntity existing && existing != this
                            && existing.worldPosition.getY() >= Stellaria.ARRIVAL_Y
                            && Math.abs(existing.worldPosition.getX() - x) <= 8 && Math.abs(existing.worldPosition.getZ() - z) <= 8) {
                        return existing;
                    }
                }
                top = Math.max(top, stellaria.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz));
            }
        }
        BlockPos center = new BlockPos(x, Math.min(top, Stellaria.MAX_ARRIVAL_Y), z);
        StellarPortalShape.buildArrival(stellaria, center, facing);
        StellarPortalControllerBlockEntity built = (StellarPortalControllerBlockEntity) stellaria.getBlockEntity(center);
        built.open(facing.getClockWise().getAxis());
        return built;
    }

    private void warn(Entity entity, Component message) {
        if (entity instanceof ServerPlayer player && level.getGameTime() - lastWarning > 40) {
            lastWarning = level.getGameTime();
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
            case STATUS -> openAxis != null ? (free() ? STATUS_FREE : STATUS_OPEN) : status;
            case DETAIL -> status == STATUS_FRAME ? missing : status == STATUS_ENERGY ? OPEN_COST : CROSS_COST;
            default -> 0;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (openAxis != null) {
            tag.putString("open", openAxis.getName());
        }
        if (link != null) {
            GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, link).ifSuccess(encoded -> tag.put("link", encoded));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        openAxis = tag.contains("open") ? Direction.Axis.byName(tag.getString("open")) : null;
        link = tag.contains("link") ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get("link")).result().orElse(null) : null;
    }
}
