package fr.piko.storage;

import java.text.CollationKey;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * Le tri et le filtre de la grille des terminaux, comme AE2 ({@code SortOrder}, {@code SortDir}, {@code Repo}) : la decision seule, sans
 * ecran ni Minecraft (le test JUnit la tient). Les reglages sont ceux du joueur (config client), communs a tous ses terminaux.
 */
public final class TerminalSort {
    /** Ce qui range les cases. La quantite (decroissante) est l'ordre des terminaux d'avant le reglage : c'est le defaut. */
    public enum Order {
        AMOUNT, NAME, MOD;

        public Order next(boolean backwards) {
            return cycle(values(), this, backwards);
        }

        /** Le sens qu'on attend de cette cle : les plus abondants d'abord, les noms et les mods de A a Z. */
        public Direction natural() {
            return this == AMOUNT ? Direction.DESCENDING : Direction.ASCENDING;
        }
    }

    public enum Direction {
        DESCENDING, ASCENDING;

        public Direction next(boolean backwards) {
            return cycle(values(), this, backwards);
        }
    }

    /**
     * Les sortes de cases que la grille montre : tout par defaut ; la chimie n'existe qu'avec Mekanism. {@link #RESOURCES} est un onglet
     * de type de ressource d'addon : lequel, c'est {@link TerminalTabs} qui le dit.
     */
    public enum Types {
        ALL, ITEMS, FLUIDS, CHEMICALS, RESOURCES;

        /** Le filtre suivant (ou precedent) parmi les sortes de Piko ; sans Mekanism, la chimie est sautee, les ressources toujours. */
        public Types next(boolean backwards, boolean chemicals) {
            Types next = cycle(values(), this, backwards);
            return next == RESOURCES || next == CHEMICALS && !chemicals ? next.next(backwards, chemicals) : next;
        }

        public boolean shows(Types kind) {
            return this == ALL || this == kind;
        }
    }

    /**
     * Ce que le tri lit d'une case : son nom affiche, le nom de son mod, sa quantite en unites (1 objet, ou 1 seau de 1 000 mB : le
     * {@code amountPerUnit} d'AE2) et sa sorte, qui departage les egalites (objets, liquides, puis chimie).
     */
    public record Key(String name, String mod, double units, Types kind) {}

    private static final Collator COLLATOR = collator();

    private TerminalSort() {}

    private static Collator collator() {
        // l'accent compte apres la lettre (« Ecorce » avec « eau »), la casse jamais : l'ordre d'un dictionnaire
        Collator collator = Collator.getInstance(Locale.ROOT);
        collator.setStrength(Collator.SECONDARY);
        return collator;
    }

    private static <E> E cycle(E[] values, Enum<?> current, boolean backwards) {
        int step = backwards ? values.length - 1 : 1;
        return values[(current.ordinal() + step) % values.length];
    }

    /**
     * Les cases rangees. Le sens ne s'applique qu'a la cle choisie : a quantite egale (ou dans un meme mod), les noms vont toujours de A a Z,
     * puis les objets avant les liquides, la chimie et les ressources d'addon ; l'ordre d'arrivee departage le reste (tri stable).
     */
    public static <T> List<T> sorted(List<T> cells, Function<T, Key> keys, Order order, Direction direction) {
        List<Sortable<T>> sortable = new ArrayList<>(cells.size());
        Map<String, CollationKey> collated = new HashMap<>();
        for (T cell : cells) {
            Key key = keys.apply(cell);
            sortable.add(new Sortable<>(cell, key, collated.computeIfAbsent(key.name(), COLLATOR::getCollationKey),
                    collated.computeIfAbsent(key.mod(), COLLATOR::getCollationKey)));
        }
        Comparator<Sortable<T>> primary = switch (order) {
            case AMOUNT -> Comparator.comparingDouble(s -> s.key().units());
            case NAME -> Comparator.comparing(Sortable::name);
            case MOD -> Comparator.comparing(Sortable::mod);
        };
        if (direction == Direction.DESCENDING) {
            primary = primary.reversed();
        }
        Comparator<Sortable<T>> byName = Comparator.comparing(Sortable::name);
        sortable.sort(primary.thenComparing(byName).thenComparing(s -> s.key().kind()));
        List<T> out = new ArrayList<>(sortable.size());
        for (Sortable<T> s : sortable) {
            out.add(s.cell());
        }
        return out;
    }

    /**
     * L'ordre fige tant que Maj est tenu (comme le {@code Repo} d'AE2 en pause) : chaque case reprend sa place dans {@code shown}, la liste
     * affichee, et les nouvelles suivent, dans l'ordre de {@code fresh}. Un Maj + clic qui vide une pile ne fait donc pas sauter la grille.
     */
    public static <T> List<T> frozen(List<T> fresh, List<T> shown, Function<T, Object> identity) {
        Map<Object, Integer> places = new HashMap<>();
        for (int i = 0; i < shown.size(); i++) {
            places.putIfAbsent(identity.apply(shown.get(i)), i);
        }
        List<T> out = new ArrayList<>(fresh);
        out.sort(Comparator.comparingInt(cell -> places.getOrDefault(identity.apply(cell), Integer.MAX_VALUE)));
        return out;
    }

    private record Sortable<T>(T cell, Key key, CollationKey name, CollationKey mod) {}
}
