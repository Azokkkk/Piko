package fr.piko.tool;

import fr.piko.Piko;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Casse en chaine des impregnations par sorte d'outil :
 * - Abatteur (hache) : les buches du meme bois reliees a celle qu'on coupe, 64 en tout au plus, si l'arbre touche des feuilles naturelles.
 *   Les feuilles posees par un joueur sont « persistantes » : une maison en bois, meme garnie de feuilles, ne tombe pas ;
 * - Filon (pioche) : les minerais du meme bloc relies (un minerai d'un autre type arrete la chaine), 32 au plus ;
 * - Eboulement (pelle) : la colonne de blocs qui tombent (sable, gravier...) au-dessus du bloc casse, 32 au plus.
 * Chaque bloc passe par {@code player.gameMode.destroyBlock}, comme le 3 x 3 du marteau ({@link AreaMining}, dont le drapeau est partage) :
 * evenement de casse (un mod de protection peut refuser chaque bloc), butin et ses impregnations (Autofonte, Aimant), une usure par bloc.
 * Jamais un bloc incassable, hors d'un chunk charge ou que le joueur n'a pas le droit de toucher ; la chaine s'arrete avant de casser l'outil.
 * Accroupi : un seul bloc. Le marteau et l'excavatrice (3 x 3) ne font jamais de chaine. Un outil devore ({@link Devouring}) non plus.
 */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class ChainMining {
    /** Buches lues pour trouver les feuilles d'un arbre : le haut d'un grand tronc est plus loin que les 64 buches coupees. */
    static final int FELLER_SCAN = 256;

    private ChainMining() {}

    /** En dernier (LOWEST) : un evenement annule par un mod de protection n'arrive pas ici, et le bloc d'origine reste avec sa chaine. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (AreaMining.busy || !(event.getPlayer() instanceof ServerPlayer player) || player.isShiftKeyDown()
                || !(event.getLevel() instanceof Level level)) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        BlockState state = event.getState();
        if (!(stack.getItem() instanceof PikoToolItem tool) || tool.kind().area() > 1 || !stack.isCorrectToolForDrops(state)) {
            return;
        }
        Infusions infusions = Devouring.effective(stack);
        BlockPos origin = event.getPos();
        Block block = state.getBlock();
        List<BlockPos> chain = List.of();
        if (infusions.has(Infusion.FELLER) && state.is(BlockTags.LOGS)) {
            chain = fell(level, origin, block);
        } else if (infusions.has(Infusion.VEIN) && state.is(Tags.Blocks.ORES)) {
            chain = connected(origin, pos -> level.isLoaded(pos) && level.getBlockState(pos).is(block), Infusion.VEIN_MAX);
        } else if (infusions.has(Infusion.LANDSLIDE) && block instanceof FallingBlock) {
            chain = column(origin, pos -> level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof FallingBlock, Infusion.LANDSLIDE_MAX);
        }
        if (chain.isEmpty()) {
            return;
        }
        AreaMining.busy = true;
        try {
            for (BlockPos pos : chain) {
                ItemStack held = player.getMainHandItem();
                if (!(held.getItem() instanceof PikoToolItem) || nearlyBroken(held)) {
                    break;
                }
                BlockState other = level.getBlockState(pos);
                if (other.isAir() || other.getDestroySpeed(level, pos) < 0 || !held.isCorrectToolForDrops(other) || !level.mayInteract(player, pos)) {
                    continue;
                }
                player.gameMode.destroyBlock(pos);
            }
        } finally {
            AreaMining.busy = false;
        }
    }

    /**
     * Il reste 2 points de durabilite ou moins : la chaine s'arrete. Le bloc d'origine use encore 1 point apres elle (l'evenement de casse
     * passe avant), l'outil garde donc au moins 1 point. Sauf si l'usure ne peut pas casser l'outil : Incassable (il s'arrete de lui-meme a
     * 1 point, {@link PikoToolItem#damageItem}) ou Surcharge qui a encore de quoi payer l'usure de ce bloc et celle du bloc d'origine
     * ({@link Infusion#OVERCHARGE_COST} chacune).
     */
    static boolean nearlyBroken(ItemStack held) {
        if (!held.isDamageableItem() || held.getMaxDamage() - held.getDamageValue() > 2) {
            return false;
        }
        Infusions infusions = Devouring.effective(held);
        if (infusions.active(Combo.UNBREAKABLE)) {
            return false;
        }
        return !(infusions.has(Infusion.OVERCHARGE) && PikoToolItem.energy(held) >= 2L * Infusion.OVERCHARGE_COST);
    }

    /** Les buches a couper avec celle d'origine (sans elle), ou rien si l'arbre ne touche aucune feuille naturelle. */
    static List<BlockPos> fell(Level level, BlockPos origin, Block log) {
        List<BlockPos> logs = connected(origin, pos -> level.isLoaded(pos) && level.getBlockState(pos).is(log), FELLER_SCAN);
        if (!naturalLeavesNear(level, origin) && logs.stream().noneMatch(pos -> naturalLeavesNear(level, pos))) {
            return List.of();
        }
        return logs.subList(0, Math.min(logs.size(), Infusion.FELLER_MAX - 1));
    }

    /** Une feuille naturelle (non persistante) parmi les 26 voisins de la position. */
    private static boolean naturalLeavesNear(Level level, BlockPos pos) {
        for (BlockPos next : neighbors(pos)) {
            if (level.isLoaded(next)) {
                BlockState state = level.getBlockState(next);
                if (state.getBlock() instanceof LeavesBlock && state.hasProperty(LeavesBlock.PERSISTENT) && !state.getValue(LeavesBlock.PERSISTENT)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Les positions reliees a {@code origin} (voisins par une face, une arete ou un coin) qui verifient {@code same}, du plus proche au plus
     * loin, sans {@code origin} : {@code max - 1} au plus, pour {@code max} blocs en tout avec celui d'origine.
     */
    static List<BlockPos> connected(BlockPos origin, Predicate<BlockPos> same, int max) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        seen.add(origin);
        queue.add(origin);
        while (!queue.isEmpty() && found.size() < max - 1) {
            for (BlockPos next : neighbors(queue.poll())) {
                if (found.size() >= max - 1) {
                    break;
                }
                if (seen.add(next) && same.test(next)) {
                    found.add(next);
                    queue.add(next);
                }
            }
        }
        return found;
    }

    /** Les positions au-dessus de {@code origin} qui verifient {@code same}, jusqu'a la premiere qui ne la verifie pas : {@code max - 1} au plus. */
    static List<BlockPos> column(BlockPos origin, Predicate<BlockPos> same, int max) {
        List<BlockPos> found = new ArrayList<>();
        for (int i = 1; i < max; i++) {
            BlockPos next = origin.above(i);
            if (!same.test(next)) {
                break;
            }
            found.add(next);
        }
        return found;
    }

    /** Les 26 voisins : faces d'abord, puis aretes et coins, pour que la chaine suive d'abord le tronc ou le filon. */
    static List<BlockPos> neighbors(BlockPos pos) {
        List<BlockPos> faces = new ArrayList<>(26);
        List<BlockPos> others = new ArrayList<>(20);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int touching = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                    if (touching == 1) {
                        faces.add(pos.offset(dx, dy, dz));
                    } else if (touching > 1) {
                        others.add(pos.offset(dx, dy, dz));
                    }
                }
            }
        }
        faces.addAll(others);
        return faces;
    }
}
