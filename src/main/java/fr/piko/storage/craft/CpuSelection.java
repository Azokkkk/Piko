package fr.piko.storage.craft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;

/**
 * Le choix de l'unite de calcul d'une fabrication, et l'explication d'un refus. Pur (ni monde ni bloc) : le service et l'ecran de plan
 * lui donnent des {@link Unit} dans l'ordre de {@code network.cpus()} (depuis l'ordinateur central), et les tests le verifient seul.
 * <ul>
 * <li>Choix automatique : parmi les unites en service, libres, alimentees, assez grandes et dont le mode accepte le demandeur, un joueur
 * prend celle qui a le plus de coprocesseurs, puis la plus petite capacite ; un automatisme, le moins de coprocesseurs, puis la plus
 * petite capacite. Le tri est stable : a egalite, l'ordre de la liste decide.</li>
 * <li>Choix a la main : les memes controles sur l'unite visee, sans le mode.</li>
 * <li>Une unite refusee compte une seule fois, pour son premier defaut : hors service, occupee, sans energie, trop petite, reservee.</li>
 * </ul>
 */
public final class CpuSelection {
    private CpuSelection() {}

    /** Qui demande la fabrication. */
    public enum Requester {
        /** Un joueur, depuis un terminal. */
        PLAYER,
        /** Un automatisme (une tache, un autre reseau...). */
        AUTOMATION
    }

    /** Les demandes qu'un coeur accepte quand l'unite est choisie automatiquement. Les valeurs se transportent par {@link #ordinal}. */
    public enum Mode {
        ANY,
        PLAYERS_ONLY,
        AUTOMATION_ONLY;

        public boolean accepts(Requester requester) {
            return switch (this) {
                case ANY -> true;
                case PLAYERS_ONLY -> requester == Requester.PLAYER;
                case AUTOMATION_ONLY -> requester == Requester.AUTOMATION;
            };
        }

        /** Le mode que donne un clic sur le bouton : on tourne, puis on revient a {@link #ANY}. */
        public Mode next() {
            return values()[(ordinal() + 1) % values().length];
        }

        /** Le mode de ce numero ; hors bornes (une valeur forgee), {@link #ANY}. */
        public static Mode byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : ANY;
        }

        /** Le mode de ce nom ; un nom inconnu (un monde ecrit a la main), {@link #ANY}. */
        public static Mode byName(String name) {
            for (Mode mode : values()) {
                if (mode.name().equals(name)) {
                    return mode;
                }
            }
            return ANY;
        }
    }

    /** L'etat d'une unite : ce qui l'empeche de prendre une tache. Les valeurs se transportent par {@link #ordinal}. */
    public enum Health {
        OK,
        /** En service, mais sa batterie est sous le minimum pour tenir un passage : un lancement y serait en pause tout de suite. */
        NO_ENERGY,
        MULTIPLE_CORES,
        CLUSTER_TOO_BIG;

        /** Le numero de cet etat ; hors bornes (une valeur forgee), {@link #OK}. */
        public static Health byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : OK;
        }

        /** Vrai si l'unite peut recevoir une tache (la grappe est valide) ; l'energie ne la met pas hors service. */
        public boolean inService() {
            return this == OK || this == NO_ENERGY;
        }

        /** Ce qui ne va pas, en quelques mots (« plusieurs coeurs dans la grappe ») : vide pour {@link #OK}. Les memes mots que la pause d'une tache. */
        public Component reason() {
            return switch (this) {
                case OK -> Component.empty();
                case NO_ENERGY -> Component.translatable("gui.piko.craft.reason.core_no_energy");
                case MULTIPLE_CORES -> Component.translatable("gui.piko.craft.reason.multiple_cores");
                case CLUSTER_TOO_BIG -> Component.translatable("gui.piko.craft.reason.cluster_too_big");
            };
        }
    }

    /** Ce que le choix sait d'une unite. */
    public record Unit(boolean idle, Health health, long capacity, int coprocessors, Mode mode) {}

    /** Les unites refusees, comptees une fois chacune, selon leur premier defaut. */
    public record Refusals(int outOfService, int busy, int noEnergy, int tooSmall, int reserved) {}

    /** L'unite choisie ({@code -1} si aucune ne convient) et pourquoi les autres ont ete refusees. */
    public record Choice(int index, Refusals refusals) {}

    /** Les defauts d'une unite, dans l'ordre ou le premier compte. */
    private enum Defect {
        OUT_OF_SERVICE, BUSY, NO_ENERGY, TOO_SMALL, RESERVED
    }

    /** Le premier defaut de l'unite pour cette demande, ou {@code null} ; {@code requester} nul : le mode n'est pas controle. */
    private static Defect defect(Unit unit, Requester requester, long memory) {
        if (!unit.health().inService()) {
            return Defect.OUT_OF_SERVICE;
        }
        if (!unit.idle()) {
            return Defect.BUSY;
        }
        if (unit.health() == Health.NO_ENERGY) {
            return Defect.NO_ENERGY;
        }
        if (unit.capacity() < memory) {
            return Defect.TOO_SMALL;
        }
        return requester != null && !unit.mode().accepts(requester) ? Defect.RESERVED : null;
    }

    /**
     * Le choix automatique pour une tache de {@code memory} unites de memoire. {@code units} est dans l'ordre de decouverte, qui
     * departage deux unites que le tri ne distingue pas.
     */
    public static Choice automatic(List<Unit> units, Requester requester, long memory) {
        int[] counts = new int[Defect.values().length];
        List<Integer> candidates = new ArrayList<>();
        for (int i = 0; i < units.size(); i++) {
            Defect defect = defect(units.get(i), requester, memory);
            if (defect == null) {
                candidates.add(i);
            } else {
                counts[defect.ordinal()]++;
            }
        }
        Refusals refusals = refusals(counts);
        if (candidates.isEmpty()) {
            return new Choice(-1, refusals);
        }
        // un joueur veut le plus rapide, un automatisme garde les rapides pour les joueurs ; a egalite, la plus petite memoire
        Comparator<Integer> byCoprocessors = Comparator.comparingInt(i -> units.get(i).coprocessors());
        Comparator<Integer> order = (requester == Requester.PLAYER ? byCoprocessors.reversed() : byCoprocessors)
                .thenComparingLong(i -> units.get(i).capacity());
        candidates.sort(order); // List.sort est stable
        return new Choice(candidates.getFirst(), refusals);
    }

    /**
     * Le choix a la main de l'unite {@code index} : elle doit etre en service, libre, alimentee et assez grande, mais son mode est
     * ignore. Un refus ne compte que cette unite ; un numero qui n'est pas dans la liste ne compte rien.
     */
    public static Choice manual(List<Unit> units, int index, long memory) {
        int[] counts = new int[Defect.values().length];
        if (index < 0 || index >= units.size()) {
            return new Choice(-1, refusals(counts));
        }
        Defect defect = defect(units.get(index), null, memory);
        if (defect == null) {
            return new Choice(index, refusals(counts));
        }
        counts[defect.ordinal()] = 1;
        return new Choice(-1, refusals(counts));
    }

    /** Les comptes par defaut, ranges dans le record. */
    private static Refusals refusals(int[] counts) {
        return new Refusals(counts[Defect.OUT_OF_SERVICE.ordinal()], counts[Defect.BUSY.ordinal()], counts[Defect.NO_ENERGY.ordinal()],
                counts[Defect.TOO_SMALL.ordinal()], counts[Defect.RESERVED.ordinal()]);
    }

    /**
     * Pourquoi aucune unite ne convient, par exemple « 2 occupees, 1 trop petite, 1 sans energie, 1 reservee aux automatismes ». Les
     * categories suivent l'ordre de la spec (hors service, occupees, trop petites, sans energie, reservees) et celles a 0 sont omises ;
     * « reservee » dit pour qui l'unite est gardee : les automatismes pour un joueur, les joueurs pour un automatisme.
     */
    public static Component explain(Refusals refusals, Requester requester) {
        String reserved = requester == Requester.PLAYER ? "reserved_automation" : "reserved_players";
        List<Component> parts = new ArrayList<>();
        addCount(parts, "out_of_service", refusals.outOfService(), false);
        addCount(parts, "busy", refusals.busy(), true);
        addCount(parts, "too_small", refusals.tooSmall(), true);
        addCount(parts, "no_energy", refusals.noEnergy(), false);
        addCount(parts, reserved, refusals.reserved(), true);
        if (parts.isEmpty()) {
            return Component.translatable("gui.piko.craft.cpu.refusal.none");
        }
        return ComponentUtils.formatList(parts, Component.literal(", "));
    }

    /** Ajoute « n ... » si {@code count} n'est pas nul ; {@code twoForms} : la cle a une forme {@code .one} et une forme {@code .many}. */
    private static void addCount(List<Component> parts, String name, int count, boolean twoForms) {
        if (count > 0) {
            String key = "gui.piko.craft.cpu.refusal." + name + (twoForms ? count == 1 ? ".one" : ".many" : "");
            parts.add(Component.translatable(key, count));
        }
    }
}
