package fr.pikofarm.machine.chamber;

import fr.piko.api.machine.MachineTier;
import fr.pikofarm.machine.FarmModularBlockEntity;
import fr.pikofarm.machine.FarmNetwork;
import fr.pikofarm.research.ResearchState;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Le controleur d'un multibloc a coque : la chambre de fusion, le fabricateur Piko. Il relit sa forme toutes les 20 ticks
 * (et au clic droit), garde le premier defaut pour l'ecran et range dans son etat de bloc si le cube est forme et son palier, celui du
 * coeur le plus faible. Defait, il garde le palier de sa derniere forme. Forme, il touche son reseau par toute sa coque, qui porte ses
 * capacites (objets, energie) ; la recherche du reseau se relit au meme rythme que la forme.
 */
public abstract class ShellMachineBlockEntity extends FarmModularBlockEntity {
    /** La forme se relit toutes les 20 ticks, pas a chaque tick ; la recherche du reseau aussi. */
    public static final int CHECK_TICKS = 20;

    // la premiere relecture vient au premier tick : un controleur recharge retrouve son defaut aussitot
    private int checkClock = CHECK_TICKS - 1;
    private Optional<Component> defect = Optional.empty();
    private List<BlockPos> reach = List.of();
    private ResearchState research = ResearchState.NONE;

    protected ShellMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int capacity, int input) {
        super(type, pos, state, slots, capacity, input);
    }

    /** La forme autour du controleur, tourne vers {@code facing} (l'exterieur) : le premier defaut nomme, ou formee et son palier. */
    protected abstract ChamberStructure.Result checkShape(Direction facing);

    /** La premiere fois que le cube se ferme (progres). */
    protected void onFormed() {}

    /** La demi-largeur du cube : 1 pour la chambre et le fabricateur (3 x 3 x 3), 2 pour l'usine universelle (5 x 5 x 5). */
    public int radius() {
        return 1;
    }

    /** La coque formee a change (ou s'est defaite, {@code reach} vide), juste avant que ses voisins relisent ses capacites. */
    protected void reachChanged(List<BlockPos> reach) {}

    /** Les places de la coque du cube de centre {@code center} (coeurs et faces, controleur compris), sans son dedans. */
    protected List<BlockPos> shell(BlockPos center) {
        return ChamberStructure.shell(center);
    }

    // --- la forme ---

    /** Relit la forme : met a jour l'etat de bloc (forme, palier) et rend le premier defaut, vide si le cube est forme. */
    public Optional<Component> validate() {
        if (level == null || level.isClientSide) {
            return defect;
        }
        BlockState state = getBlockState();
        ChamberStructure.Result result = checkShape(state.getValue(FusionChamberBlock.FACING));
        boolean changed = !result.defect().equals(defect) || result.formed() != formed();
        boolean formedNow = result.formed() && !formed();
        defect = result.defect();
        BlockPos center = center();
        List<BlockPos> before = reach;
        reach = result.formed() ? shell(center) : List.of();
        if (!before.equals(reach)) {
            reachChanged(reach);
        }
        MachineTier tier = result.formed() ? result.tier() : tier();
        BlockState next = state.setValue(FusionChamberBlock.FORMED, result.formed()).setValue(MachineTier.PROPERTY, tier);
        if (next != state) {
            level.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
        }
        if (next != state || !before.equals(reach)) {
            // les capacites de la coque (tremies, cables, caches) suivent la forme : l'ancienne coque (controleur tourne) et la nouvelle
            Set<BlockPos> shell = new LinkedHashSet<>(before);
            shell.addAll(shell(center));
            shellChanged(shell);
        }
        if (changed) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        if (formedNow) {
            onFormed();
        }
        setChanged();
        return defect;
    }

    /**
     * Les voisins de la coque relisent ses capacites : les caches (Mekanism, interfaces de Piko) les redemandent, et les tuyaux de
     * Piko, qui ne calculent leurs cotes qu'a la mise a jour de leurs voisins, se relient ou se detachent.
     */
    private void shellChanged(Collection<BlockPos> shell) {
        for (BlockPos pos : shell) {
            level.invalidateCapabilities(pos);
        }
        for (BlockPos pos : shell) {
            level.getBlockState(pos).updateNeighbourShapes(level, pos, Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Le controleur casse (ou decharge) : sa coque ne sert plus ses poignees, les caches branches dessus les relachent. Juste apres
     * le chargement, la coque n'est pas encore relue : l'etat de bloc dit si elle existe.
     */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) {
            Collection<BlockPos> shell = formed() ? shell(center()) : reach;
            for (BlockPos pos : shell) {
                level.invalidateCapabilities(pos);
            }
        }
    }

    /** Vrai si le cube est juste a la derniere relecture. */
    public boolean formed() {
        return getBlockState().getOptionalValue(FusionChamberBlock.FORMED).orElse(false);
    }

    /** Le premier defaut de la derniere relecture, vide si le cube est forme. */
    public Optional<Component> defect() {
        return defect;
    }

    /** Le centre du cube : derriere le controleur, a {@link #radius()} blocs. */
    public BlockPos center() {
        return worldPosition.relative(getBlockState().getValue(FusionChamberBlock.FACING).getOpposite(), radius());
    }

    /** Ce qui se dessine au centre du cube, hors du bloc du controleur. */
    public AABB renderBox() {
        return new AABB(center()).inflate(radius());
    }

    /** La recherche du reseau, relue avec la forme. */
    protected ResearchState research() {
        return research;
    }

    /** Le palier du multibloc : celui de son coeur le plus faible, range dans l'etat de bloc par la relecture. */
    @Override
    public MachineTier tier() {
        return getBlockState().getOptionalValue(MachineTier.PROPERTY).orElse(MachineTier.BASE);
    }

    /** Un produit par cycle : le palier joue sur la puissance, pas sur un lot. */
    @Override
    protected int batch() {
        return 1;
    }

    /** Forme, le multibloc touche son reseau par toute sa coque : le controleur n'a qu'une face libre, pour la baie a modules. */
    @Override
    protected List<BlockPos> networkReach() {
        if (reach.isEmpty()) {
            return List.of(worldPosition);
        }
        List<BlockPos> all = new ArrayList<>(reach.size());
        all.add(worldPosition);
        reach.stream().filter(pos -> !pos.equals(worldPosition)).forEach(all::add);
        return all;
    }

    /** La forme se relit meme quand le module redstone arrete la machine. */
    @Override
    public void serverTick() {
        if (++checkClock >= CHECK_TICKS) {
            checkClock = 0;
            validate();
            research = FarmNetwork.research(level, networkReach());
        }
        super.serverTick();
    }

    // --- le defaut, pour l'ecran du client ---

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // la mise a jour du client seule porte la marque : le defaut pour l'ecran
        if (tag.getBoolean("shell_sync")) {
            defect = tag.contains("defect", Tag.TAG_STRING) ? Optional.of(Component.translatable(tag.getString("defect"),
                    tag.getInt("defect_x"), tag.getInt("defect_y"), tag.getInt("defect_z"))) : Optional.empty();
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean("shell_sync", true);
        defect.ifPresent(d -> {
            if (d.getContents() instanceof TranslatableContents t && t.getArgs().length == 3) {
                tag.putString("defect", t.getKey());
                tag.putInt("defect_x", ((Number) t.getArgs()[0]).intValue());
                tag.putInt("defect_y", ((Number) t.getArgs()[1]).intValue());
                tag.putInt("defect_z", ((Number) t.getArgs()[2]).intValue());
            }
        });
        return tag;
    }
}
