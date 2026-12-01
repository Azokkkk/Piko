package fr.piko.storage;

import fr.piko.stellaria.StellariaAdvancements;
import fr.piko.storage.craft.ClusterPart;
import fr.piko.storage.craft.ClusterScan;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Les grappes de calcul d'un monde : un cache des grappes (comme celui de {@link StorageNetworkManager}), invalide a chaque pose ou
 * casse d'une piece, et la mise a jour de {@link #FORMED} sur chacune. Seul le coeur fait foi pour travailler ({@code FORMED} ne
 * sert qu'a l'affichage) : une grappe qui change pendant une tache ne l'arrete pas.
 */
public final class CraftingClusters {
    /** Vrai sur chaque bloc d'une grappe qui travaille : exactement un coeur, et pas plus de 512 blocs. */
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    /** Le progres d'une grappe formee, accorde par {@link #awardFormed}. */
    private static final String CLUSTER_ADVANCEMENT = "autocraft_cluster";

    private static final Map<Level, Map<BlockPos, ClusterScan.Cluster>> CACHE = new WeakHashMap<>();
    /** Les progres de grappe qui attendent leur tache, par monde (un monde d'un serveur arrete s'en va avec lui). */
    private static final Map<Level, Set<PendingAward>> PENDING = new WeakHashMap<>();
    private static int scans;
    private static int generation;

    private CraftingClusters() {}

    /** Un progres de grappe planifie : ce joueur, cette case. */
    private record PendingAward(UUID player, BlockPos pos) {}

    /** La grappe de cette piece (vide si ce n'en est pas une). Une grappe a cheval sur un chunk non charge n'est pas gardee. */
    public static ClusterScan.Cluster cluster(Level level, BlockPos member) {
        Map<BlockPos, ClusterScan.Cluster> byPos = CACHE.computeIfAbsent(level, l -> new HashMap<>());
        ClusterScan.Cluster cached = byPos.get(member);
        if (cached != null) {
            return cached;
        }
        scans++;
        ClusterScan.Cluster cluster = ClusterScan.scan(member, pos -> partAt(level, pos), level::isLoaded);
        if (cluster.complete()) {
            for (BlockPos pos : cluster.members()) {
                byPos.put(pos, cluster);
            }
        }
        return cluster;
    }

    /** Parcours faits depuis le demarrage (un par grappe absente du cache) : pour les tests, qui verifient que FORMED ne relance rien. */
    public static int scans() {
        return scans;
    }

    public static void invalidate(Level level) {
        CACHE.remove(level);
        generation++;
    }

    /**
     * Un numero qui change a chaque invalidation des grappes : ce qu'un bloc a retenu d'une grappe n'est plus valable quand il change
     * (le coeur garde la sienne pour un tick, et la reprend si une piece est posee ou retiree entre-temps).
     */
    public static int generation() {
        return generation;
    }

    /**
     * La garde de {@code onPlace} de toute piece de grappe : seulement quand le bloc change. La mise a jour de {@link #FORMED} repasse par
     * la pose du meme bloc, et relancerait le parcours sans fin.
     */
    public static void placed(Level level, BlockPos pos, BlockState state, BlockState oldState) {
        if (!oldState.is(state.getBlock())) {
            changed(level, pos);
        }
    }

    /** La garde de {@code onRemove} de toute piece de grappe : seulement quand le bloc disparait (voir {@link #placed}). */
    public static void removed(Level level, BlockPos pos, BlockState state, BlockState newState) {
        if (!state.is(newState.getBlock())) {
            changed(level, pos);
        }
    }

    /**
     * Une piece vient d'etre posee ou retiree en {@code pos} : les grappes et le reseau sont a recalculer, et {@link #FORMED} suit
     * la nouvelle forme de la grappe de {@code pos} et de chacune de ses voisines (une casse peut en couper une en deux). Une grappe
     * deja vue n'est pas reparcourue.
     */
    public static void changed(Level level, BlockPos pos) {
        invalidate(level);
        StorageNetworkManager.invalidate(level);
        if (level.isClientSide) {
            return;
        }
        Set<BlockPos> seen = new HashSet<>();
        show(level, pos, seen);
        for (Direction direction : Direction.values()) {
            show(level, pos.relative(direction), seen);
        }
    }

    /**
     * Le progres « Le cerveau de l'usine » : accorde au joueur qui pose une piece d'une grappe formee qui a au moins une memoire (coeur
     * pose en premier ou en dernier). Appele par {@code setPlacedBy} de chaque piece, pendant {@code useOn} : NeoForge n'a pas encore lance
     * {@code BlockEvent.EntityPlaceEvent}, qu'une protection (FTB Chunks pour un non-membre) peut annuler, et le bloc serait alors remis
     * comme avant. Le progres attend donc le tick suivant, par une tache du serveur ({@code tell} : {@code execute}, depuis le fil du
     * serveur, tournerait tout de suite) : elle ne l'accorde que si le meme bloc est toujours la et que la grappe, parcourue a neuf sur les
     * blocs (sans le cache), est formee avec de la memoire. Une seule tache par joueur et par case tant qu'elle attend.
     */
    public static void awardFormed(Level level, BlockPos pos, @Nullable LivingEntity placer) {
        if (level.isClientSide || !(placer instanceof ServerPlayer player) || StellariaAdvancements.has(player, CLUSTER_ADVANCEMENT)) {
            return;
        }
        Block placed = level.getBlockState(pos).getBlock();
        PendingAward pending = new PendingAward(player.getUUID(), pos.immutable());
        if (!PENDING.computeIfAbsent(level, l -> new HashSet<>()).add(pending)) {
            return;
        }
        MinecraftServer server = player.server;
        server.tell(new TickTask(server.getTickCount(), () -> {
            Set<PendingAward> waiting = PENDING.get(level);
            if (waiting != null) {
                waiting.remove(pending);
            }
            if (!player.hasDisconnected() && !StellariaAdvancements.has(player, CLUSTER_ADVANCEMENT) && stillFormed(level, pending.pos(), placed)) {
                StellariaAdvancements.award(player, CLUSTER_ADVANCEMENT);
            }
        }));
    }

    /** Le bloc pose est toujours en {@code pos}, et sa grappe, parcourue a neuf, est formee avec de la memoire. */
    private static boolean stillFormed(Level level, BlockPos pos, Block placed) {
        if (!level.isLoaded(pos) || !level.getBlockState(pos).is(placed)) {
            return false;
        }
        ClusterScan.Cluster cluster = ClusterScan.scan(pos, member -> partAt(level, member), level::isLoaded);
        return cluster.formed() && cluster.capacity() > 0;
    }

    /**
     * Une entite (le coeur, l'ecran) est creee apres la pose de son bloc, avec l'etat qu'on posait : celui d'avant que la pose ait mis a jour
     * {@link #FORMED} (dans {@code onPlace}, donc avant que l'entite existe). Si elle le gardait, tout ce qu'elle ecrit ensuite dans le
     * monde a partir de son etat (le voyant POWERED, plus tard LIT) remettrait FORMED a faux. Elle l'aligne sur le monde en se chargeant.
     */
    public static void alignState(BlockEntity entity) {
        Level level = entity.getLevel();
        if (level != null && !level.isClientSide) {
            BlockState actual = level.getBlockState(entity.getBlockPos());
            if (actual.is(entity.getBlockState().getBlock()) && actual != entity.getBlockState()) {
                entity.setBlockState(actual);
            }
        }
    }

    private static void show(Level level, BlockPos pos, Set<BlockPos> seen) {
        if (seen.contains(pos) || !level.isLoaded(pos) || partAt(level, pos) == null) {
            return;
        }
        ClusterScan.Cluster cluster = cluster(level, pos);
        boolean formed = cluster.formed();
        for (BlockPos member : cluster.members()) {
            seen.add(member);
            BlockState state = level.getBlockState(member);
            if (state.hasProperty(FORMED) && state.getValue(FORMED) != formed) {
                level.setBlock(member, state.setValue(FORMED, formed), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Nullable
    private static ClusterPart partAt(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof CraftingClusterPart part ? part.clusterPart() : null;
    }
}
