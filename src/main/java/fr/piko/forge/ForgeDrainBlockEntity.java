package fr.piko.forge;

import com.mojang.logging.LogUtils;
import fr.piko.fluid.PikoFluid;
import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoFluids;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.slf4j.Logger;

/**
 * Drain de forge : donne acces a la couche du bas (tuyau en extraction) et accepte les liquides Piko
 * (plasma pour chauffer, metal deja fondu). Le controleur s'en sert aussi pour pousser le metal dehors, vers {@link #targets()}.
 * Son reglage redstone ({@link Redstone}) l'ouvre ou le ferme : ferme, il ne pousse rien et un tuyau n'en tire rien. Le bloc le montre
 * ({@link #syncState()}) : le filet de metal sur sa face (OPEN) et son voyant redstone (REDSTONE).
 */
public class ForgeDrainBlockEntity extends PikoBlockEntity {
    private static final Logger LOGGER = LogUtils.getLogger();
    @Nullable
    private BlockPos controller;
    /** La face par laquelle il pousse, ou {@code null} : toutes celles qui touchent un bloc hors de la forge. */
    @Nullable
    private Direction pushSide;
    /** Faux pour un drain d'un monde d'avant les faces multiples, tant que {@link #checkOldSides()} ne l'a pas regarde. */
    private boolean sidesChecked = true;
    private Redstone redstone = Redstone.ALWAYS;
    /** Faux apres un chargement, tant que {@link #serverTick()} n'a pas recale l'etat du bloc sur le reglage relu. */
    private boolean stateChecked = true;

    /**
     * Le reglage redstone, change d'un clic droit main vide : il coule toujours (comme avant, par defaut), seulement avec un signal (comme le
     * robinet de Tinkers), ou un signal l'arrete. Sauve par son rang : ne pas changer l'ordre. Son nom ({@link #getSerializedName()}) est
     * aussi la valeur de la propriete REDSTONE du bloc.
     */
    public enum Redstone implements StringRepresentable {
        ALWAYS("always"), WITH_SIGNAL("with_signal"), WITHOUT_SIGNAL("without_signal");

        private final String key;

        Redstone(String key) {
            this.key = key;
        }

        @Override
        public String getSerializedName() {
            return key;
        }

        public Redstone next() {
            return values()[(ordinal() + 1) % values().length];
        }

        /** Coule-t-il, selon qu'il recoit un signal ou non. */
        public boolean flows(boolean powered) {
            return switch (this) {
                case ALWAYS -> true;
                case WITH_SIGNAL -> powered;
                case WITHOUT_SIGNAL -> !powered;
            };
        }

        /** Le rang sauve ; un rang inconnu, ou l'absence de cle (un drain d'avant), donne {@link #ALWAYS}. */
        static Redstone byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : ALWAYS;
        }
    }

    public ForgeDrainBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.FORGE_DRAIN.get(), pos, state);
    }

    public void link(@Nullable BlockPos controller) {
        this.controller = controller;
    }

    /** La face par laquelle il pousse, ou {@code null} : toutes. */
    @Nullable
    public Direction pushSide() {
        return pushSide;
    }

    public Redstone redstone() {
        return redstone;
    }

    public void setRedstone(Redstone mode) {
        if (mode != redstone) {
            redstone = mode;
            setChanged();
        }
        syncState();
    }

    /**
     * Recale l'etat du bloc (OPEN, REDSTONE) sur le reglage et le signal recu, cote serveur ; ne fait un {@code setBlock} que s'il differe
     * (jamais a chaque tick), sans prevenir les voisins. Appele au changement de reglage, au changement d'un voisin, au premier tick apres un
     * chargement (un drain d'un monde d'avant, ou regle avant cette mise a jour) et par le controleur toutes les 20 ticks.
     */
    public void syncState() {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = level.getBlockState(worldPosition);
        if (!state.hasProperty(ForgeBlocks.Drain.OPEN)) {
            return;
        }
        BlockState next = state.setValue(ForgeBlocks.Drain.OPEN, open()).setValue(ForgeBlocks.Drain.REDSTONE, redstone);
        if (next != state) {
            level.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void serverTick() {
        if (!stateChecked) {
            stateChecked = true;
            syncState();
        }
    }

    /** Ouvert : il pousse le metal et un tuyau peut en tirer, selon son reglage et le signal qu'il recoit. */
    public boolean open() {
        return level == null || redstone.flows(level.hasNeighborSignal(worldPosition));
    }

    /** Le message du clic droit : « Redstone : il coule avec un signal (ferme) ». */
    public Component redstoneMessage() {
        return Component.translatable("message.piko.drain.redstone", Component.translatable("message.piko.drain.redstone." + redstone.key),
                Component.translatable(open() ? "message.piko.drain.open" : "message.piko.drain.closed"));
    }

    public void setPushSide(@Nullable Direction side) {
        sidesChecked = true;
        if (side != pushSide) {
            pushSide = side;
            setChanged();
        }
    }

    /**
     * Les reservoirs ou il pousse le metal, dans l'ordre de {@link Direction} : fixe sur une face, ce qu'elle touche (comme avant) ; sinon chaque
     * face qui touche un bloc a liquide hors de la forge (ni ses briques, ni sa vitre, ni un drain, un controleur ou un chauffage).
     */
    public List<IFluidHandler> targets() {
        checkOldSides();
        List<IFluidHandler> out = new ArrayList<>(1);
        for (Direction side : Direction.values()) {
            Direction fixed = sidesChecked ? pushSide : getBlockState().getValue(ForgeBlocks.Drain.FACING);
            if (fixed != null ? side == fixed : outside(side)) {
                IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, worldPosition.relative(side), side.getOpposite());
                if (target != null) {
                    out.add(target);
                }
            }
        }
        return out;
    }

    // un bloc charge, hors de la forge et qui n'est pas de l'air, sur cette face
    private boolean outside(Direction side) {
        BlockPos at = worldPosition.relative(side);
        if (!level.isLoaded(at)) {
            return false;
        }
        BlockState state = level.getBlockState(at);
        return !state.isAir() && !state.is(PikoBlocks.FORGE_BRICKS.get()) && !state.is(PikoBlocks.FORGE_GLASS.get())
                && !state.is(PikoBlocks.FORGE_DRAIN.get()) && !state.is(PikoBlocks.FORGE_CONTROLLER.get()) && !state.is(PikoBlocks.INDUCTION_HEATER.get());
    }

    /**
     * Un drain d'un monde d'avant (sans la marque {@code sides_checked}) poussait par sa face FACING seule : il passe a toutes les faces si cela
     * ne change rien (aucun autre bloc a liquide ne le touche hors de la forge), sinon il garde cette face, et le journal le dit. Attend que ses
     * six voisins soient charges ; ne se fait qu'une fois.
     */
    private void checkOldSides() {
        if (sidesChecked || level == null || level.isClientSide) {
            return;
        }
        for (Direction side : Direction.values()) {
            if (!level.isLoaded(worldPosition.relative(side))) {
                return;
            }
        }
        Direction facing = getBlockState().getValue(ForgeBlocks.Drain.FACING);
        Set<Direction> before = new HashSet<>();
        Set<Direction> after = new HashSet<>();
        for (Direction side : Direction.values()) {
            boolean tank = level.getCapability(Capabilities.FluidHandler.BLOCK, worldPosition.relative(side), side.getOpposite()) != null;
            if (tank && side == facing) {
                before.add(side);
            }
            if (tank && outside(side)) {
                after.add(side);
            }
        }
        sidesChecked = true;
        pushSide = after.equals(before) ? null : facing;
        if (pushSide != null) {
            LOGGER.info("Drain de forge en {} : il garde sa face {}, car sur toutes les faces il pousserait vers {} au lieu de {}",
                    worldPosition.toShortString(), facing.getName(), after, before);
        }
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (pushSide != null) {
            tag.putByte("push_side", (byte) fr.piko.block.PushSides.id(pushSide));
        }
        tag.putBoolean("sides_checked", sidesChecked);
        if (redstone != Redstone.ALWAYS) {
            tag.putByte("redstone", (byte) redstone.ordinal());
        }
    }

    /**
     * Sans {@code sides_checked}, il vient d'un monde d'avant les faces multiples : {@link #checkOldSides()} le regardera. L'etat du bloc
     * (OPEN, REDSTONE) sera recale sur le reglage relu au premier tick.
     */
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        pushSide = fr.piko.block.PushSides.byId(tag.getByte("push_side"));
        sidesChecked = tag.getBoolean("sides_checked");
        redstone = Redstone.byId(tag.getByte("redstone"));
        // l'etat du bloc se recale au tick suivant, pas pendant le chargement du chunk
        stateChecked = false;
    }

    @Nullable
    private ForgeControllerBlockEntity forge() {
        if (controller == null || level == null || !(level.getBlockEntity(controller) instanceof ForgeControllerBlockEntity forge)
                || !forge.isFormed()) {
            return null;
        }
        return forge;
    }

    public final IFluidHandler fluids = new IFluidHandler() {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            ForgeControllerBlockEntity forge = forge();
            return forge == null ? FluidStack.EMPTY : forge.bottom();
        }

        @Override
        public int getTankCapacity(int tank) {
            ForgeControllerBlockEntity forge = forge();
            return forge == null ? 0 : forge.capacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return PikoFluids.of(stack) != null;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            ForgeControllerBlockEntity forge = forge();
            PikoFluid fluid = PikoFluids.of(resource);
            // Des gaz, seuls l'hydrogene et l'oxygene servent a la forge
            boolean useful = fluid != null && (!fluid.gas() || fluid == PikoFluid.HYDROGEN || fluid == PikoFluid.OXYGEN);
            return forge == null || !useful ? 0 : forge.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            ForgeControllerBlockEntity forge = forge();
            if (forge == null || !open() || !FluidStack.isSameFluidSameComponents(resource, forge.bottom())) {
                return FluidStack.EMPTY;
            }
            return forge.drainBottom(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            ForgeControllerBlockEntity forge = forge();
            return forge == null || !open() ? FluidStack.EMPTY : forge.drainBottom(maxDrain, action);
        }
    };
}
