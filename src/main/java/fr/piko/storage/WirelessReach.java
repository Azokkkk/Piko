package fr.piko.storage;

import fr.piko.registry.PikoDataComponents;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * D'ou un terminal sans fil atteint son reseau. La liaison designe toujours l'ordinateur central (rien ne change pour un terminal deja
 * relie). La portee se compte depuis la source la plus proche du meme reseau : l'ordinateur central lui-meme ({@value #CONTROLLER_RANGE}
 * blocs, comme avant les points d'acces) ou un point d'acces sans fil en service ({@link WirelessAccessPointBlockEntity#range}), dans la
 * dimension de l'ordinateur central. Comme dans AE2, ou la portee se compte depuis le point d'acces le plus proche.
 * <p>
 * Hors de portee de toutes, une carte de portee prend le relais (comme la carte Quantum Bridge d'AE2WTLib) : la carte de portee illimitee
 * ({@link #CARD_DIMENSION}) dans la dimension de l'ordinateur central, la carte interdimensionnelle ({@link #CARD_ALL}) partout. Le terminal
 * se decharge alors plus vite : {@value #COST_CARD} FE/t, et {@value #COST_OTHER_DIMENSION} FE/t depuis une autre dimension.
 * <p>
 * L'ordinateur central doit etre charge : Piko ne force aucun chunk. Quand il ne l'est pas, ses points d'acces sont ceux vus la derniere fois
 * qu'il l'etait ({@link #LAST_SOURCES}, en memoire seulement) : de quoi dire « base non chargee » a qui est a portee, et « hors de portee »
 * aux autres, sans jamais charger un chunk pour le savoir.
 */
public final class WirelessReach {
    public static final int CONTROLLER_RANGE = WirelessTerminalItem.RANGE;
    /** Decharge du terminal, en FE par tick : a portee d'une source, par la carte dans la meme dimension, depuis une autre dimension. */
    public static final int COST_IN_RANGE = WirelessTerminalItem.COST_PER_TICK;
    public static final int COST_CARD = 20;
    public static final int COST_OTHER_DIMENSION = 50;
    /** Les cartes de portee ({@link PikoDataComponents#WIRELESS_RANGE_CARD}) : 0 sans carte. */
    public static final int CARD_DIMENSION = 1;
    public static final int CARD_ALL = 2;

    /** D'ou se compte la portee : l'ordinateur central, ou un point d'acces. Leur numero part au client ({@link TerminalMenu}). */
    public enum Source { CONTROLLER, ACCESS_POINT }

    /** Une source : sa position, sa sorte et sa portee en blocs. */
    record Place(BlockPos pos, Source source, int range) {}

    /**
     * Ce que le terminal atteint. {@code problem} : la cle du probleme ({@code unlinked}, {@code other_dimension}, {@code unloaded},
     * {@code too_far}, {@code empty}), ou {@code null} s'il atteint son reseau. {@code source}, {@code distance} et {@code range} : la source
     * la plus proche d'atteindre le joueur (celle dont il est le moins loin du bord), pour dire d'ou se compte la portee ; distance 0 d'une
     * autre dimension. {@code cost} : sa decharge en FE par tick tant qu'il est ouvert, selon ce qui le relie.
     */
    public record Reach(@Nullable String problem, Source source, int distance, int range, int cost) {
        static Reach failed(String problem) {
            return new Reach(problem, Source.CONTROLLER, 0, CONTROLLER_RANGE, COST_IN_RANGE);
        }
    }

    // les points d'acces en service de chaque ordinateur central, vus la derniere fois qu'il etait charge
    private static final Map<GlobalPos, List<Place>> LAST_SOURCES = new HashMap<>();

    private WirelessReach() {}

    /** La carte de portee du terminal : 0, {@link #CARD_DIMENSION} ou {@link #CARD_ALL}. */
    public static int card(ItemStack stack) {
        return stack.getOrDefault(PikoDataComponents.WIRELESS_RANGE_CARD.get(), 0);
    }

    /**
     * Ce que le terminal {@code stack}, tenu par {@code player}, atteint. Cote client, le serveur seul sait : rien n'y est calcule (le menu
     * recoit ce que le serveur voit).
     */
    public static Reach of(ItemStack stack, Player player) {
        GlobalPos link = WirelessTerminalItem.link(stack);
        if (link == null) {
            return Reach.failed("unlinked");
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return new Reach(null, Source.CONTROLLER, 0, CONTROLLER_RANGE, COST_IN_RANGE);
        }
        ServerLevel level = server.getLevel(link.dimension());
        if (level == null) {
            return Reach.failed("unlinked");
        }
        int card = card(stack);
        Reach reach = level == player.level() ? sameDimension(level, link, player, card) : otherDimension(level, link, card);
        if (reach.problem() == null && WirelessTerminalItem.energy(stack) < reach.cost()) {
            return new Reach("empty", reach.source(), reach.distance(), reach.range(), reach.cost());
        }
        return reach;
    }

    /** Depuis une autre dimension : seule la carte interdimensionnelle y mene, et l'ordinateur central doit etre charge. */
    private static Reach otherDimension(ServerLevel level, GlobalPos link, int card) {
        if (card < CARD_ALL) {
            return Reach.failed("other_dimension");
        }
        return new Reach(level.isLoaded(link.pos()) ? null : "unloaded", Source.CONTROLLER, 0, CONTROLLER_RANGE, COST_OTHER_DIMENSION);
    }

    /**
     * Dans la dimension de l'ordinateur central : la source dont le joueur est le moins loin du bord. A portee d'une source, ou au-dela avec
     * une carte, il atteint le reseau si l'ordinateur central est charge ; sinon, hors de portee.
     */
    private static Reach sameDimension(ServerLevel level, GlobalPos link, Player player, int card) {
        boolean loaded = level.isLoaded(link.pos());
        Place best = null;
        double bestGap = Double.MAX_VALUE;
        double bestDistance = 0;
        for (Place place : sources(level, link, loaded)) {
            double distance = Math.sqrt(player.distanceToSqr(Vec3.atCenterOf(place.pos())));
            double gap = distance - place.range();
            if (gap < bestGap) {
                best = place;
                bestGap = gap;
                bestDistance = distance;
            }
        }
        int distance = (int) Math.min(Integer.MAX_VALUE, Math.floor(bestDistance));
        if (bestGap <= 0) {
            return new Reach(loaded ? null : "unloaded", best.source(), distance, best.range(), COST_IN_RANGE);
        }
        if (card >= CARD_DIMENSION) {
            return new Reach(loaded ? null : "unloaded", best.source(), distance, best.range(), COST_CARD);
        }
        return new Reach("too_far", best.source(), distance, best.range(), COST_IN_RANGE);
    }

    /**
     * Les sources du reseau de {@code link} : l'ordinateur central d'abord (toujours, meme casse : la liaison designe sa position), puis
     * les points d'acces en service de son reseau. Ordinateur non charge : ceux vus la derniere fois.
     */
    private static List<Place> sources(ServerLevel level, GlobalPos link, boolean loaded) {
        List<Place> places = new ArrayList<>();
        places.add(new Place(link.pos(), Source.CONTROLLER, CONTROLLER_RANGE));
        if (!loaded) {
            places.addAll(LAST_SOURCES.getOrDefault(link, List.of()));
            return places;
        }
        List<Place> points = new ArrayList<>();
        for (BlockPos pos : StorageNetworkManager.graph(level, link.pos()).accessPoints()) {
            if (level.getBlockEntity(pos) instanceof WirelessAccessPointBlockEntity point && point.isActive()) {
                points.add(new Place(pos, Source.ACCESS_POINT, point.range()));
            }
        }
        if (points.isEmpty()) {
            LAST_SOURCES.remove(link);
        } else {
            LAST_SOURCES.put(link, List.copyOf(points));
        }
        places.addAll(points);
        return places;
    }

    /**
     * Ce qui dit d'ou se compte la portee, sous le probleme : pour {@code too_far}, la source la plus proche, sa distance et sa portee ;
     * pour {@code other_dimension} et {@code unloaded}, ce qu'il faut. {@code null} pour les autres. Le voile du terminal et le message du
     * terminal simple le montrent.
     */
    @Nullable
    public static Component detail(@Nullable String problem, Source source, int distance, int range) {
        if (problem == null) {
            return null;
        }
        return switch (problem) {
            case "too_far" -> Component.translatable(source == Source.ACCESS_POINT ? "gui.piko.terminal.wireless.from_access_point"
                    : "gui.piko.terminal.wireless.from_controller", distance, range);
            case "other_dimension", "unloaded" -> Component.translatable("gui.piko.terminal.wireless." + problem + ".detail");
            default -> null;
        };
    }

    /** Le message rouge du terminal sans fil simple qui refuse de s'ouvrir : le probleme et, hors de portee, d'ou se compte la portee. */
    public static Component message(Reach reach) {
        if ("too_far".equals(reach.problem())) {
            return Component.translatable("message.piko.wireless.too_far." + (reach.source() == Source.ACCESS_POINT ? "access_point" : "controller"),
                    reach.distance(), reach.range());
        }
        return Component.translatable("message.piko.wireless." + reach.problem());
    }

    /** Le niveau de l'ordinateur central d'un terminal relie, ou {@code fallback} (non relie, dimension inconnue, cote client). */
    public static Level networkLevel(@Nullable GlobalPos link, Level fallback) {
        if (link == null || fallback.getServer() == null) {
            return fallback;
        }
        ServerLevel level = fallback.getServer().getLevel(link.dimension());
        return level == null ? fallback : level;
    }
}
