package fr.piko.stellaria.boss;

import fr.piko.Piko;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * L'arene gardee : autour d'un boss qui la garde ({@link StellariaBoss#guardsArena}), au combat comme au repos, un joueur en survie ne
 * casse ni ne pose de bloc, et les explosions epargnent la zone. Les creatifs et les spectateurs construisent quand meme ; une machine
 * (faux joueur) non : une foreuse ne doit pas creuser l'arene. Les anciens boss ne gardent rien.
 */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class ArenaGuard {
    /** La zone gardee depasse le rayon de l'arene de 4 blocs, a l'horizontale. */
    public static final int MARGIN = 4;
    /** Elle descend de 8 blocs sous le sol de l'arene... */
    public static final int BELOW = 8;
    /** ...et monte de 24 blocs au-dessus. */
    public static final int ABOVE = 24;
    /** Ou chercher un boss dont la zone couvre un bloc : le boss derive de 16 blocs autour de son point d'attache. */
    public static final int SEARCH_RANGE = StellariaBoss.ARENA_RANGE;

    private ArenaGuard() {}

    /** Vrai si ce bloc est dans la zone d'un boss qui garde son arene. Appele a chaque evenement de bloc : une seule recherche d'entites. */
    public static boolean guarded(Level level, BlockPos pos) {
        if (level.isClientSide) {
            return false;
        }
        for (StellariaBoss boss : level.getEntitiesOfClass(StellariaBoss.class, new AABB(pos).inflate(SEARCH_RANGE), StellariaBoss::guardsArena)) {
            if (inZone(boss, pos)) {
                return true;
            }
        }
        return false;
    }

    /** La zone d'un boss : le rayon de son arene plus la marge a l'horizontale, de BELOW sous le sol a ABOVE au-dessus. */
    private static boolean inZone(StellariaBoss boss, BlockPos pos) {
        int reach = boss.arenaRadius() + MARGIN;
        BlockPos home = boss.home();
        return Math.abs(pos.getX() - home.getX()) <= reach && Math.abs(pos.getZ() - home.getZ()) <= reach
                && pos.getY() >= boss.arenaFloorY() - BELOW && pos.getY() <= boss.arenaFloorY() + ABOVE;
    }

    /** Creatif et spectateur sont libres ; les machines et la survie sont refusees. */
    private static boolean refused(Player player) {
        return player.isFakePlayer() || !(player.isCreative() || player.isSpectator());
    }

    private static void refuse(Player player) {
        if (player instanceof ServerPlayer && !player.isFakePlayer()) {
            player.displayClientMessage(Component.translatable("message.piko.boss.arena_guarded"), true);
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (refused(event.getPlayer()) && event.getLevel() instanceof Level level && guarded(level, event.getPos())) {
            event.setCanceled(true);
            refuse(event.getPlayer());
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        Entity entity = event.getEntity();
        if (entity instanceof Player player && refused(player) && event.getLevel() instanceof Level level && guarded(level, event.getPos())) {
            event.setCanceled(true);
            refuse(player);
        }
    }

    /**
     * Les explosions (creeper, TNT, Create...) ne touchent pas la zone gardee. Une seule recherche de boss par explosion, autour de la
     * boite des blocs touches ; sans boss gardien, on sort tout de suite.
     */
    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        List<BlockPos> blown = event.getAffectedBlocks();
        Level level = event.getLevel();
        if (blown.isEmpty() || level.isClientSide) {
            return;
        }
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos pos : blown) {
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        AABB box = new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(SEARCH_RANGE);
        List<StellariaBoss> guards = level.getEntitiesOfClass(StellariaBoss.class, box, StellariaBoss::guardsArena);
        if (guards.isEmpty()) {
            return;
        }
        blown.removeIf(pos -> guards.stream().anyMatch(boss -> inZone(boss, pos)));
    }
}
