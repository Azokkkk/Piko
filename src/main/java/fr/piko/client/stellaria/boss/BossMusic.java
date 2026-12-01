package fr.piko.client.stellaria.boss;

import fr.piko.Piko;
import fr.piko.stellaria.boss.StellariaBoss;
import java.util.Comparator;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

/**
 * La musique de combat des boss de Stellaria (client seulement : le code commun ne la connait pas). Tant qu'un boss vivant est a
 * 48 blocs ou moins du joueur, sa musique remplace celle du monde et tourne en boucle (sans delai : a sa fin, elle repart aussitot).
 * Quand il n'y a plus de boss, sa musique s'arrete et celle du monde reprend.
 * <p>
 * Le boss est cherche dans le niveau au plus toutes les 20 ticks ; entre deux recherches on garde celui qu'on a trouve, tant qu'il
 * est vivant, dans le niveau du joueur et a portee.
 */
@EventBusSubscriber(modid = Piko.MOD_ID, value = Dist.CLIENT)
public final class BossMusic {
    private static final int SEARCH_EVERY = 20;
    private static final double RANGE_SQR = (double) StellariaBoss.ARENA_RANGE * StellariaBoss.ARENA_RANGE;

    /** Le boss en cours, et la musique qu'il demande (la meme tant qu'il demande la meme). */
    @Nullable
    private static StellariaBoss boss;
    @Nullable
    private static Music music;
    /** Prochain temps de jeu ou chercher un boss, tant qu'on n'en a pas. */
    private static long nextSearch;

    private BossMusic() {}

    /** En dernier parmi les autres : la musique de combat l'emporte sur celle du monde et des autres mods. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void select(SelectMusicEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        StellariaBoss fighting = null;
        if (minecraft.player != null && minecraft.level != null) {
            fighting = nearbyBoss(minecraft.player, minecraft.level);
        } else {
            // hors d'un monde : le boss garde son niveau client, qu'on ne veut pas retenir d'un monde a l'autre
            boss = null;
            nextSearch = 0;
        }
        if (fighting != null) {
            if (music == null || music.getEvent() != fighting.music()) {
                music = new Music(fighting.music(), 0, 0, true);
            }
            event.setMusic(music);
        } else if (music != null) {
            // plus de boss : on coupe sa musique si elle joue encore, la musique du monde reprendra
            ResourceLocation track = music.getEvent().value().getLocation();
            if (event.getPlayingMusic() != null && track.equals(event.getPlayingMusic().getLocation())) {
                event.setMusic(null);
            }
            music = null;
        }
    }

    /** Le boss vivant le plus proche a 48 blocs ou moins, ou rien. */
    @Nullable
    private static StellariaBoss nearbyBoss(LocalPlayer player, ClientLevel level) {
        if (boss != null && !stillFighting(boss, player, level)) {
            boss = null;
        }
        long now = level.getGameTime();
        // un temps de jeu en arriere : un autre monde, on cherche tout de suite
        if (boss == null && (now >= nextSearch || now < nextSearch - SEARCH_EVERY)) {
            nextSearch = now + SEARCH_EVERY;
            boss = level.getEntitiesOfClass(StellariaBoss.class, player.getBoundingBox().inflate(StellariaBoss.ARENA_RANGE),
                    candidate -> stillFighting(candidate, player, level)).stream()
                    .min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
        }
        return boss;
    }

    private static boolean stillFighting(StellariaBoss candidate, LocalPlayer player, ClientLevel level) {
        return candidate.isAlive() && candidate.level() == level && candidate.distanceToSqr(player) <= RANGE_SQR;
    }
}
